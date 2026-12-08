# LLD: M17 Transport Documents Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | M17 |
| Module Name | Transport Documents |
| Purpose | Generate and store LR, e-way bill, invoices, POD and document pack; driver wallet; QR verification |
| Requirements | FR-61, FR-186 – FR-192, FR-24 (booking uploads), LC-08 |
| Web Screens | WS-CUS-10, WS-OWN-12, WS-PUB-02 |
| APIs | API-DOC-01 … API-DOC-06 |
| Tables | T-transport_documents, T-eway_bills, T-files |
| Events | Consumes EVT-19 (→ LR), EVT-20 (→ POD PDF, invoice); publishes EVT-36 DocumentGenerated |

---

## 2. Business Rules

### 2.1 LR (FR-186)
Generated on PickupConfirmed: number format `LR/{yy}/{owner-code}/{seq}`, with consignor, consignee, vehicle, driver, goods, qty, weight, freight and terms.

### 2.2 E-way Bill (FR-187)
If `goods_value ≥ legal limit` → generate via GSP adapter (or upload existing) and update Part-B (vehicle) on transshipment.

### 2.3 Weighbridge Slips (FR-188)
Stored as documents of type `WEIGHBRIDGE`.

### 2.4 Document Pack (FR-190)
Merge LR + e-way bill + invoice + POD + photos into one PDF (API-DOC-02). Bulk zip for many trips (W20, API-DOC-06), run as async job.

### 2.5 Driver Wallet (FR-191)
API-DOC-04 returns RC, insurance, permit, DL, LR and e-way bill of current trip (cached offline in app).

### 2.6 QR (FR-192)
Each PDF has QR → `/verify/{code}` (WS-PUB-02) showing document validity and hash.

---

## 3. Class Diagram

```
com.transtrack.core.documents/
├── api/
│   ├── DocumentController.java
│   ├── dto/
│   │   ├── DocumentListResponse.java
│   │   ├── DocumentPackResponse.java
│   │   ├── EwayBillRequest.java
│   │   ├── EwayBillResponse.java
│   │   ├── DriverWalletResponse.java
│   │   ├── VerifyResponse.java
│   │   └── BulkDownloadRequest.java
│   └── OpenAPI annotations
├── application/
│   ├── GetTripDocumentsUseCase.java
│   ├── GetDocumentPackUseCase.java
│   ├── GenerateEwayBillUseCase.java
│   ├── GetDriverWalletUseCase.java
│   ├── VerifyDocumentUseCase.java
│   └── BulkDownloadDocumentsUseCase.java
├── domain/
│   ├── TransportDocument.java (Entity)
│   ├── DocumentType.java (Enum: LR, EWAY, INVOICE, POD, WEIGHBRIDGE, INSURANCE, PACK)
│   ├── EwayBill.java (Entity)
│   ├── DocumentGenerator.java (Domain service)
│   ├── PdfMerger.java (Domain service)
│   └── QrCodeService.java
├── infrastructure/
│   ├── TransportDocumentRepository.java (JPA)
│   ├── EwayBillRepository.java (JPA)
│   ├── FileRepository.java (JPA)
│   ├── GspAdapter.java (Resilience4j)
│   ├── PdfGenerator.java (Thymeleaf + Flying Saucer/OpenPDF)
│   └── ZipService.java
├── events/
│   └── DocumentGeneratedEvent.java
├── jobs/
│   └── (none - async via @Async)
└── package-info.java (@ApplicationModule)
```

---

## 4. API Specifications

### 4.1 API-DOC-01: Get Trip Documents
```yaml
api_id: API-DOC-01
name: Get Trip Documents
method: GET
path: /api/v1/trips/{tripId}/documents
roles: [CUSTOMER, OWNER, DRIVER, BIZ_BOOKER, BIZ_ADMIN]
headers: { Authorization: Bearer <jwt> }
validations:
  - caller has access to trip
effects:
  - return all documents for trip
response_200: { documents: [{ docId, type, number, fileUrl, qrCode, createdAt }] }
errors: [ERR-ACCESS-NOT_OWNER]
requirements: [FR-190]
```

### 4.2 API-DOC-02: Get Document Pack (Merged PDF)
```yaml
api_id: API-DOC-02
name: Get Merged Document Pack
method: GET
path: /api/v1/trips/{tripId}/documents/pack
roles: [CUSTOMER, OWNER, DRIVER, BIZ_BOOKER, BIZ_ADMIN]
headers: { Authorization: Bearer <jwt> }
validations:
  - caller has access to trip
effects:
  - merge LR, e-way bill, invoice, POD, photos into single PDF
  - return pre-signed download URL
response_200: { packUrl, expiresAt, serverTime }
errors: [ERR-ACCESS-NOT_OWNER]
requirements: [FR-190]
```

### 4.3 API-DOC-03: E-way Bill
```yaml
api_id: API-DOC-03
name: Generate/Attach/Update E-way Bill
method: POST
path: /api/v1/trips/{tripId}/eway-bills
roles: [CUSTOMER, OWNER, DRIVER, BIZ_BOOKER, BIZ_ADMIN]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  action: enum [GENERATE, ATTACH, UPDATE_PART_B]
  ewbNo: string (for ATTACH/UPDATE_PART_B)
  vehicleNumber: string (for UPDATE_PART_B)
  gspData: object (for GENERATE)
validations:
  - caller has access to trip
  - GENERATE: goods_value ≥ legal limit
  - UPDATE_PART_B: on transshipment
effects:
  - GENERATE: call GSP adapter, store EWB
  - ATTACH: store provided EWB number
  - UPDATE_PART_B: call GSP to update vehicle
response_200: { ewbId, ewbNo, validUntil, status, serverTime }
errors: [ERR-ACCESS-NOT_OWNER, ERR-UPSTREAM-UNAVAILABLE]
requirements: [FR-187]
```

### 4.4 API-DOC-04: Driver Document Wallet
```yaml
api_id: API-DOC-04
name: Driver Document Wallet
method: GET
path: /api/v1/drivers/me/wallet
roles: [DRIVER]
headers: { Authorization: Bearer <jwt> }
query_params:
  tripId: uuid (optional, defaults to current trip)
validations:
  - driver has access to trip
effects:
  - return RC, insurance, permit, DL, LR, e-way bill for trip
  - cached for offline use
response_200: { documents: [{ type, number, fileUrl, expiryDate, qrCode }] }
errors: [ERR-ACCESS-NOT_OWNER]
requirements: [FR-191]
```

### 4.5 API-DOC-05: QR Verification
```yaml
api_id: API-DOC-05
name: QR Verification Page
method: GET
path: /api/v1/verify/{code}
roles: [PUBLIC]
headers: {}
validations:
  - code exists in T-transport_documents.qr_code
effects:
  - return document validity, hash, issued date
response_200: { documentType, number, issuedAt, valid, hash, serverTime }
errors: []
requirements: [FR-192]
```

### 4.6 API-DOC-06: Bulk Document Download
```yaml
api_id: API-DOC-06
name: Bulk Download Document Packs
method: POST
path: /api/v1/documents/bulk-download
roles: [CUSTOMER, OWNER, BIZ_BOOKER, BIZ_ADMIN]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  tripIds: array of uuid (required)
validations:
  - caller has access to all trips
  - max 50 trips per request
effects:
  - async job: generate zip of document packs
  - return jobId, notify when ready
response_200: { jobId, status: PROCESSING, serverTime }
errors: [ERR-ACCESS-NOT_OWNER, ERR-VALIDATION]
requirements: [W20]
```

---

## 5. Database Schema (DDL)

```sql
-- V71__documents_transport_documents.sql
CREATE TABLE transport_documents (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    trip_id                 uuid NOT NULL REFERENCES trips(id),
    type                    varchar(20) NOT NULL,  -- LR, EWAY, INVOICE, POD, WEIGHBRIDGE, INSURANCE, PACK
    number                  varchar(100),
    file_id                 uuid NOT NULL REFERENCES files(id),
    qr_code                 varchar(64) NOT NULL UNIQUE,
    hash                    varchar(64) NOT NULL,  -- SHA-256 of PDF
    version                 integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_transport_doc_qr ON transport_documents(qr_code);
CREATE INDEX ix_transport_doc_trip ON transport_documents(trip_id);

-- V72__documents_eway_bills.sql
CREATE TABLE eway_bills (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    trip_id                 uuid NOT NULL REFERENCES trips(id),
    ewb_no                  varchar(20) NOT NULL,
    valid_until             timestamptz,
    part_b_vehicle          varchar(20),
    status                  varchar(20) NOT NULL DEFAULT 'GENERATED',
    version                 integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now(),
    updated_at              timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_eway_bills_trip ON eway_bills(trip_id);
```

---

## 6. Events

### EVT-36: DocumentGenerated
```json
{
  "eventId": "uuid",
  "type": "DocumentGenerated",
  "occurredAt": "2026-12-07T10:30:00Z",
  "version": 1,
  "data": {
    "tripId": "uuid",
    "docType": "LR",
    "docId": "uuid",
    "number": "LR/26/ABC/00123"
  }
}
```
- Topic: `doc-events`
- Producer: M17
- Consumers: M13 (notifications)

---

## 7. Document Generation Flow

### 7.1 LR Generation (on EVT-19 PickupConfirmed)
```mermaid
sequenceDiagram
    participant M10 as TripModule
    participant KF as Kafka
    participant M17 as DocumentModule
    participant PG as PdfGenerator
    participant S3 as S3
    participant M13 as NotificationService
    
    M10->>KF: EVT-19 PickupConfirmed
    KF->>M17: Consume
    M17->>M17: Build LR data (consignor, consignee, vehicle, driver, goods, freight)
    M17->>PG: Render LR template (Thymeleaf)
    PG-->>M17: PDF bytes
    M17->>S3: Upload (documents/lr/{tripId}.pdf)
    M17->>DB: Create TransportDocument (type=LR, qr_code, hash)
    M17->>KF: EVT-36 DocumentGenerated
    KF->>M13: N-17 (POD+invoice ready) - later on delivery
```

### 7.2 Document Pack Merge
```mermaid
sequenceDiagram
    actor U as User
    participant API as DocumentController
    participant PM as PdfMerger
    participant S3 as S3
    
    U->>API: GET /trips/{id}/documents/pack
    API->>PM: Fetch all document PDFs for trip
    PM->>PM: Merge in order: LR, EWB, Invoice, POD, Photos
    PM->>S3: Upload merged pack
    API-->>U: Pre-signed download URL
```

---

## 8. Test Cases

| Test ID | Scenario | Expected |
|---------|----------|----------|
| TC-M17-01 | Get trip documents | 200 + list of documents |
| TC-M17-02 | Get document pack (merged PDF) | 200 + packUrl |
| TC-M17-03 | Generate e-way bill (GSP) | 200 + ewbNo, validUntil |
| TC-M17-04 | Attach existing e-way bill | 200 + ewbId |
| TC-M17-05 | Update Part-B on transshipment | 200 + updated |
| TC-M17-06 | Driver wallet (current trip) | 200 + RC, insurance, permit, DL, LR, EWB |
| TC-M17-07 | QR verification | 200 + validity, hash |
| TC-M17-08 | Bulk download (async) | 200 + jobId, zip ready later |
| TC-M17-09 | LR generated on pickup | EVT-19 → LR created |
| TC-M17-10 | POD PDF generated on delivery | EVT-20 → POD + Invoice created |

---

## 9. Traceability

| Requirement | API | Table | Event | Test |
|-------------|-----|-------|-------|------|
| FR-61 | API-DOC-01, 02 | T-transport_documents | EVT-20 | TC-M17-01, 02 |
| FR-186 | - | T-transport_documents | EVT-19 (consume) | TC-M17-09 |
| FR-187 | API-DOC-03 | T-eway_bills | - | TC-M17-03 to 05 |
| FR-188 | API-DOC-01 | T-transport_documents (WEIGHBRIDGE) | - | - |
| FR-189 | API-TRP-08 | - | - | - |
| FR-190 | API-DOC-01, 02, 06 | T-transport_documents | - | TC-M17-01, 02, 08 |
| FR-191 | API-DOC-04 | T-transport_documents | - | TC-M17-06 |
| FR-192 | API-DOC-05 | T-transport_documents | - | TC-M17-07 |
| FR-24 | API-DOC-01 | T-transport_documents | - | - |
| LC-08 | API-DOC-01 | T-invoices | - | - |