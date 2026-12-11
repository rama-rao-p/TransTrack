# LLD: M03 KYC & Verification Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | M03 |
| Module Name | KYC & Verification |
| Purpose | Collect and verify owner, driver and vehicle documents; track expiry |
| Requirements | FR-08, FR-09, FR-10, FR-11, FR-104, LC-06, LC-09 |
| Web Screens | WS-COM-03, WS-ADM-05 |
| APIs | API-KYC-01 … API-KYC-05, API-FILE-01, API-FILE-02 |
| Tables | T-kyc_documents, T-files |
| Events | EVT-02 KycStatusChanged, EVT-03 DocumentExpiring |
| Jobs | JOB-08 DocumentExpiryReminderJob |
| Config | CFG-21 |
| Errors | ERR-KYC-NOT_VERIFIED, ERR-KYC-DOC_EXPIRED |

---

## 2. Business Rules

### 2.1 Document Types
| Role | Required Documents |
|------|-------------------|
| Driver | DL, ID_PROOF, PHOTO |
| Owner | ID_PROOF, PAN, GST (optional), BANK_PROOF |
| Vehicle | RC, INSURANCE, PERMIT, FITNESS, PUC |

### 2.2 Role-Separated Onboarding & Driver License Verification Flow
1. **`ADMIN_SUPER` Boundary:** `ADMIN_SUPER` provisions `ADMIN_OPS` users and does **not** onboard or approve vehicles.
2. **Owner & Vehicle Onboarding by `ADMIN_OPS`:**
   - `ADMIN_OPS` onboards **Vehicle Owners (`OWNER`)** and uploads Owner KYC documents (`ID_PROOF`, `PAN`, `GST`, `BANK_PROOF`) to private MinIO storage.
   - `ADMIN_OPS` registers **Vehicles** under that Owner and uploads all 5 required compliance documents (`RC`, `INSURANCE`, `PERMIT`, `FITNESS`, `PUC`) to MinIO (`vehicles.is_verified = TRUE`, initial `vehicles.status = 'UNAVAILABLE'`).
3. **Driver License Verification (SARATHI First -> `ADMIN_OPS` Fallback):**
   - `OWNER` enters Driver details and sends an invitation (`M04`).
   - Driver uploads **DL photo**, **unique `license_number`**, and **valid `license_expiry` date** (`> CURRENT_DATE`), stored securely in private **MinIO**.
   - System attempts automated verification via **SARATHI API** where available (`AUTO_VERIFIED` -> `APPROVED`); otherwise routes the submission to **`ADMIN_OPS` for manual verification**.
   - Only **`APPROVED` and non-expired** Drivers can receive trips or be assigned for active dispatch.
   - Admin (`ADMIN_OPS` / `ADMIN_SUPER`) can **suspend a Driver (`drivers.kyc_status = 'SUSPENDED'`)** for compliance issues, immediately blocking new trip assignments.

### 2.3 Status Machine
```
UPLOADED → AUTO_VERIFIED / UNDER_REVIEW → APPROVED / REJECTED (reason) → EXPIRED
```

### 2.4 Gate Rules (FR-11, FR-104)
- Vehicle "verified" only if RC, Insurance, Permit, Fitness, PUC are `APPROVED` and not expired
- Driver "verified" only if DL + ID + Photo are approved
- DL class must match vehicle class (LC-09)

### 2.5 File Storage
- KYC files in S3 `kyc/` prefix, **KMS-encrypted**
- Download URLs last 5 min, every view audited (LC-06)

### 2.6 Insurance, Permit, Fitness & PUC Expiry Handling (`JOB-08 DocumentExpiryReminderJob`)
1. Runs daily via Quartz (`JOB-08`) and sends reminders **30, 15, and 7 days** before expiry to **both `OWNER` and `ADMIN_OPS`** (FR-10).
2. On expiry date (`expires_at < CURRENT_DATE`):
   - Marks `kyc_documents.status = 'EXPIRED'`.
   - Marks the vehicle non-verified (`vehicles.is_verified = FALSE`, and `status = 'UNAVAILABLE'` when idle; for expired DL, marks `drivers.kyc_status = 'EXPIRED'`).
   - **Automatically pauses active Customer listings** (`listings.status = 'PAUSED'`) so expired vehicles cannot receive new bookings.
   - Requires renewed documents uploaded to MinIO and approved by `ADMIN_OPS` before the vehicle can be published/made available again.

---

## 3. Class Diagram

```
com.transtrack.core.kyc/
├── api/
│   ├── KycController.java
│   ├── dto/
│   │   ├── KycDocumentRequest.java
│   │   ├── KycDocumentResponse.java
│   │   ├── KycQueueItemResponse.java
│   │   ├── KycDecisionRequest.java
│   │   ├── AutoVerifyRequest.java
│   │   └── FileUploadUrlResponse.java
│   └── OpenAPI annotations
├── application/
│   ├── UploadDocumentUseCase.java
│   ├── GetMyDocumentsUseCase.java
│   ├── GetReviewQueueUseCase.java
│   ├── DecideDocumentUseCase.java
│   ├── AutoVerifyUseCase.java
│   └── GetFileUrlUseCase.java
├── domain/
│   ├── KycDocument.java (Entity)
│   ├── KycSubjectType.java (Enum: USER, VEHICLE)
│   ├── KycDocType.java (Enum: DL, ID_PROOF, PHOTO, PAN, GST, BANK_PROOF, RC, INSURANCE, PERMIT, FITNESS, PUC)
│   ├── KycStatus.java (Enum: UPLOADED, AUTO_VERIFIED, UNDER_REVIEW, APPROVED, REJECTED, EXPIRED)
│   ├── KycVerificationPolicy.java (Domain service)
│   └── VerificationAdapter.java (Interface for VAHAN/SARATHI/DigiLocker)
├── infrastructure/
│   ├── KycDocumentRepository.java (JPA)
│   ├── FileRepository.java (JPA)
│   ├── VahanAdapter.java (Resilience4j)
│   ├── SarathiAdapter.java (Resilience4j)
│   ├── DigiLockerAdapter.java (Resilience4j)
│   └── S3FileService.java (pre-signed URLs)
├── events/
│   ├── KycStatusChangedEvent.java
│   └── DocumentExpiringEvent.java
├── jobs/
│   └── DocumentExpiryReminderJob.java
└── package-info.java (@ApplicationModule)
```

---

## 4. API Specifications

### 4.1 API-KYC-01: Add Document
```yaml
api_id: API-KYC-01
name: Add KYC Document
method: POST
path: /api/v1/kyc/documents
roles: [CUSTOMER, OWNER, DRIVER, BIZ_ADMIN, BIZ_BOOKER, BIZ_APPROVER, BIZ_FINANCE, BIZ_VIEWER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  subjectType: enum [USER, VEHICLE]
  subjectId: uuid (vehicleId if VEHICLE, else userId from token)
  docType: enum [DL, ID_PROOF, PHOTO, PAN, GST, BANK_PROOF, RC, INSURANCE, PERMIT, FITNESS, PUC]
  docNumber: string (optional, encrypted at rest)
  fileId: uuid (from API-FILE-01)
  expiryDate: date (optional)
validations:
  - subject exists and belongs to caller (or admin)
  - fileId valid and uploaded
  - docType valid for subjectType
  - expiryDate > today if provided
effects:
  - create T-kyc_documents with status=UPLOADED
  - if adapter available → trigger async auto-verify
  - else → status=UNDER_REVIEW
response_200: { documentId, status, autoVerifyTriggered: boolean, serverTime }
errors: [ERR-VALIDATION, ERR-ACCESS-NOT_OWNER]
requirements: [FR-08, FR-09]
```

### 4.2 API-KYC-02: Get My Documents
```yaml
api_id: API-KYC-02
name: Get My KYC Documents
method: GET
path: /api/v1/kyc/documents
roles: [CUSTOMER, OWNER, DRIVER, BIZ_ADMIN, BIZ_BOOKER, BIZ_APPROVER, BIZ_FINANCE, BIZ_VIEWER]
headers: { Authorization: Bearer <jwt> }
request_body: {}
validations:
  - user authenticated
effects:
  - return all documents for user + their vehicles
response_200: { documents: [{ documentId, subjectType, subjectId, docType, status, expiryDate, rejectReason, verifiedAt, source }] }
errors: []
requirements: [FR-10]
```

### 4.3 API-KYC-03: Admin Review Queue
```yaml
api_id: API-KYC-03
name: Admin KYC Review Queue
method: GET
path: /api/v1/admin/kyc/queue
roles: [ADMIN_SUPER, ADMIN_OPS, ADMIN_FINANCE, ADMIN_SUPPORT]
headers: { Authorization: Bearer <jwt> }
request_body: {}
query_params:
  status: enum [UNDER_REVIEW, AUTO_VERIFIED]
  docType: string (optional)
  page: int
  size: int
validations:
  - admin role
effects:
  - return paginated queue with file download URLs (audited)
response_200: { items: [...], page, size, total }
errors: [ERR-AUTH-ROLE_NOT_ALLOWED]
requirements: [FR-08, FR-09]
```

### 4.4 API-KYC-04: Admin Decision
```yaml
api_id: API-KYC-04
name: Approve/Reject KYC Document
method: POST
path: /api/v1/admin/kyc/documents/{documentId}/decision
roles: [ADMIN_SUPER, ADMIN_OPS, ADMIN_FINANCE, ADMIN_SUPPORT]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  action: enum [APPROVE, REJECT]
  rejectReason: string (required if REJECT)
validations:
  - document in UNDER_REVIEW or AUTO_VERIFIED
  - rejectReason provided if REJECT
effects:
  - update status to APPROVED/REJECTED
  - if APPROVED: check vehicle/driver verification gates
  - publish EVT-02 KycStatusChanged
  - if vehicle becomes verified → resume paused listings
  - if vehicle becomes unverified → pause active listings
response_200: { documentId, status, vehicleVerified: boolean, driverVerified: boolean, serverTime }
errors: [ERR-VALIDATION, ERR-ACCESS-NOT_OWNER]
requirements: [FR-08, FR-09]
```

### 4.5 API-KYC-05: Auto-Verify
```yaml
api_id: API-KYC-05
name: Trigger Auto-Verification
method: POST
path: /api/v1/kyc/verify/{type}
roles: [CUSTOMER, OWNER, DRIVER, BIZ_ADMIN, BIZ_BOOKER, BIZ_APPROVER, BIZ_FINANCE, BIZ_VIEWER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  subjectType: enum [USER, VEHICLE]
  subjectId: uuid
  docType: enum [RC, DL]
  docNumber: string
validations:
  - subject exists and belongs to caller
  - docType matches type (RC→VEHICLE, DL→USER)
effects:
  - call appropriate adapter (VAHAN/SARATHI/DigiLocker)
  - update document with result
  - publish EVT-02
response_200: { documentId, status, details, serverTime }
errors: [ERR-VALIDATION, ERR-ACCESS-NOT_OWNER, ERR-UPSTREAM-UNAVAILABLE]
requirements: [LC-09]
```

### 4.6 API-FILE-01: Pre-signed Upload URL
```yaml
api_id: API-FILE-01
name: Get Pre-signed S3 Upload URL
method: POST
path: /api/v1/files/upload-url
roles: [CUSTOMER, OWNER, DRIVER, BIZ_ADMIN, BIZ_BOOKER, BIZ_APPROVER, BIZ_FINANCE, BIZ_VIEWER, ADMIN_SUPER, ADMIN_OPS, ADMIN_FINANCE, ADMIN_SUPPORT]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  contentType: string (image/*, application/pdf)
  category: enum [KYC, TRIP_PHOTO, POD, RECEIPT, GOODS_PHOTO, WEIGHBRIDGE, DOCUMENT]
  maxSizeBytes: integer (default 5MB)
validations:
  - contentType allowed for category
  - maxSizeBytes ≤ limit (CFG-29)
effects:
  - generate pre-signed PUT URL for S3 key: `{category}/{userId}/{uuid}.{ext}`
  - create T-files record with status=PENDING_UPLOAD
response_200: { fileId, uploadUrl, expiresAt, s3Key, serverTime }
errors: [ERR-VALIDATION]
requirements: [FR-24, FR-40, FR-58]
```

### 4.7 API-FILE-02: Pre-signed Download URL
```yaml
api_id: API-FILE-02
name: Get Pre-signed Download URL
method: GET
path: /api/v1/files/{fileId}/download-url
roles: [CUSTOMER, OWNER, DRIVER, BIZ_ADMIN, BIZ_BOOKER, BIZ_APPROVER, BIZ_FINANCE, BIZ_VIEWER, ADMIN_SUPER, ADMIN_OPS, ADMIN_FINANCE, ADMIN_SUPPORT]
headers: { Authorization: Bearer <jwt> }
request_body: {}
validations:
  - file exists
  - if KYC: caller is owner or admin (audit log)
effects:
  - generate pre-signed GET URL (5 min TTL)
  - if KYC: write audit log
response_200: { downloadUrl, expiresAt, serverTime }
errors: [ERR-ACCESS-NOT_OWNER, ERR-VALIDATION]
requirements: [LC-06]
```

---

## 5. Database Schema (DDL)

```sql
-- V11__kyc_documents.sql
CREATE TABLE kyc_documents (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    subject_type        varchar(10) NOT NULL,  -- USER, VEHICLE
    subject_id          uuid NOT NULL,
    doc_type            varchar(20) NOT NULL,
    doc_number_enc      text,                   -- KMS encrypted
    file_id             uuid NOT NULL REFERENCES files(id),
    expiry_date         date,
    status              varchar(20) NOT NULL DEFAULT 'UPLOADED',
    reject_reason       text,
    verified_by         uuid,                   -- admin user or 'AUTO'
    source              varchar(10) NOT NULL DEFAULT 'MANUAL',  -- AUTO, MANUAL
    version             integer NOT NULL DEFAULT 0,
    created_at          timestamptz NOT NULL DEFAULT now(),
    updated_at          timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_kyc_subject ON kyc_documents(subject_type, subject_id);
CREATE INDEX ix_kyc_expiry ON kyc_documents(expiry_date) WHERE status IN ('APPROVED', 'AUTO_VERIFIED');
CREATE INDEX ix_kyc_status ON kyc_documents(status);

-- V12__files.sql
CREATE TABLE files (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    owner_id            uuid NOT NULL REFERENCES users(id),
    s3_key              text NOT NULL,
    content_type        varchar(100) NOT NULL,
    size                bigint NOT NULL,
    sha256              varchar(64),
    category            varchar(30) NOT NULL,
    encrypted           boolean NOT NULL DEFAULT true,
    status              varchar(20) NOT NULL DEFAULT 'PENDING_UPLOAD',
    version             integer NOT NULL DEFAULT 0,
    created_at          timestamptz NOT NULL DEFAULT now(),
    updated_at          timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_files_owner ON files(owner_id);
CREATE INDEX ix_files_category ON files(category);
```

---

## 6. Events

### EVT-02: KycStatusChanged
```json
{
  "eventId": "uuid",
  "type": "KycStatusChanged",
  "occurredAt": "2026-12-07T10:30:00Z",
  "version": 1,
  "data": {
    "subjectType": "VEHICLE",
    "subjectId": "uuid",
    "docType": "RC",
    "status": "APPROVED",
    "vehicleVerified": true,
    "driverVerified": false
  }
}
```
- Topic: `kyc-events`
- Producer: M03
- Consumers: M04 (fleet status), M06 (listing gate), M13 (notification)

### EVT-03: DocumentExpiring
```json
{
  "eventId": "uuid",
  "type": "DocumentExpiring",
  "occurredAt": "2026-12-07T10:30:00Z",
  "version": 1,
  "data": {
    "subjectType": "VEHICLE",
    "subjectId": "uuid",
    "docType": "INSURANCE",
    "daysLeft": 7,
    "expiryDate": "2026-12-14"
  }
}
```
- Topic: `kyc-events`
- Producer: M03 (JOB-08)
- Consumers: M13 (N-23 notification)

---

## 7. Jobs

### JOB-08: DocumentExpiryReminderJob
- **Schedule**: Daily 09:00
- **Action**: 
  - Find documents with expiry_date in (30, 15, 7) days and status=APPROVED
  - Publish EVT-03 for each → N-23 notification
  - Find documents with expiry_date = today → set status=EXPIRED
  - If vehicle document expired → check all 5 docs; if any expired → vehicle.verified=false, pause active listings (EVT-06), notify owner

---

## 8. Configuration Parameters

| CFG Key | Default | Scope | Description |
|---------|---------|-------|-------------|
| CFG-21.kyc.expiryReminderDays | [30, 15, 7] | Global | Reminder days before expiry |

---

## 9. Error Codes

| Code | HTTP | When |
|------|------|------|
| ERR-KYC-NOT_VERIFIED | 422 | Action needs verified driver/vehicle |
| ERR-KYC-DOC_EXPIRED | 422 | Document expired |

---

## 10. Sequence Diagrams

### 10.1 KYC Upload & Auto-Verify Flow
```mermaid
sequenceDiagram
    actor U as Owner/Driver
    participant FE as Frontend
    participant API as KycController
    participant US as UploadService
    participant S3 as S3
    participant KYC as KycDocumentRepository
    participant VA as VahanAdapter
    participant KF as Kafka
    
    U->>FE: Select document type, take photo
    FE->>API: POST /files/upload-url {category: KYC}
    API-->>FE: {fileId, uploadUrl}
    FE->>S3: PUT file to uploadUrl
    FE->>API: POST /kyc/documents {subjectType, subjectId, docType, fileId}
    API->>KYC: Save document (UPLOADED)
    API->>VA: Async verify (RC→VAHAN)
    VA-->>API: Verified
    API->>KYC: Update status=APPROVED, source=AUTO
    API->>KF: Publish KycStatusChanged
    KF->>M06: Check vehicle verified gate
    KF->>M13: Notify owner (N-24)
```

### 10.2 Admin Manual Review Flow
```mermaid
sequenceDiagram
    actor A as Admin
    participant FE as Admin Portal
    participant API as KycController
    participant KYC as KycDocumentRepository
    participant S3 as S3
    participant KF as Kafka
    
    A->>FE: Open KYC queue
    FE->>API: GET /admin/kyc/queue
    API-->>FE: Queue items with download URLs
    A->>FE: View document (audited)
    FE->>API: GET /files/{id}/download-url
    API->>S3: Generate pre-signed URL (5 min)
    API-->>FE: Download URL
    A->>FE: Approve/Reject
    FE->>API: POST /admin/kyc/documents/{id}/decision {action: APPROVE}
    API->>KYC: Update status
    API->>KF: Publish KycStatusChanged
```

---

## 11. Security Considerations

1. **KMS Encryption**: `doc_number_enc` encrypted with AWS KMS; never in plaintext.
2. **S3 Encryption**: KYC bucket encrypted with KMS; bucket policy restricts access.
3. **Audit Logging**: Every KYC document view by admin logged (LC-06).
4. **Short-lived URLs**: Upload/download URLs expire in 5 min.
5. **Adapter Resilience**: Resilience4j circuit breaker on VAHAN/SARATHI/DigiLocker calls.

---

## 12. Test Cases

| Test ID | Scenario | Expected |
|---------|----------|----------|
| TC-M03-01 | Upload driver DL + auto-verify (SARATHI) | Status=AUTO_VERIFIED, EVT-02 |
| TC-M03-02 | Upload vehicle RC + auto-verify (VAHAN) | Status=AUTO_VERIFIED, vehicle verified |
| TC-M03-03 | Upload document, adapter down | Status=UNDER_REVIEW, manual queue |
| TC-M03-04 | Admin approves document | Status=APPROVED, EVT-02 |
| TC-M03-05 | Admin rejects with reason | Status=REJECTED, rejectReason stored |
| TC-M03-06 | Document expires (JOB-08) | Status=EXPIRED, vehicle unverified if critical doc |
| TC-M03-07 | Get pre-signed URL for KYC | 200 + uploadUrl, fileId |
| TC-M03-08 | Download KYC file (admin) | 200 + downloadUrl, audit logged |
| TC-M03-09 | Download KYC file (non-owner) | 403 ERR-ACCESS-NOT_OWNER |
| TC-M03-10 | Reminder at 30/15/7 days (JOB-08) | EVT-03 published, N-23 sent |
| TC-M03-11 | DL class mismatch vehicle class | Auto-verify fails, manual review |
| TC-M03-12 | Vehicle verified → listing publish allowed | M06 gate passes |

---

## 13. Traceability

| Requirement | API | Table | Event | Job | Test |
|-------------|-----|-------|-------|-----|------|
| FR-08 | API-KYC-01, 03, 04 | T-kyc_documents | EVT-02 | - | TC-M03-01 to 05 |
| FR-09 | API-KYC-01, 03, 04, 05 | T-kyc_documents | EVT-02 | - | TC-M03-01 to 05 |
| FR-10 | API-KYC-02 | T-kyc_documents | EVT-03 | JOB-08 | TC-M03-06, 10 |
| FR-11 | - | T-kyc_documents | EVT-02 | - | TC-M03-12 |
| FR-104 | - | T-kyc_documents | EVT-02 | - | TC-M03-12 |
| LC-06 | API-FILE-02 | T-files | - | - | TC-M03-08, 09 |
| LC-09 | API-KYC-05 | T-kyc_documents | EVT-02 | - | TC-M03-11 |