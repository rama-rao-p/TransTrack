# LLD: M02 User Profile, Consent & Privacy Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | M02 |
| Module Name | User Profile, Consent & Privacy |
| Purpose | Profile, addresses, language, notification preferences, legal acceptance, consent, data requests, account deletion |
| Requirements | FR-04, FR-07, FR-19 (saved addresses), FR-66, NFR-05, NFR-14, LC-01, LC-03, LC-04, LC-05, LC-10, LC-11, LC-12 |
| Web Screens | WS-COM-02, WS-COM-06 |
| APIs | API-USR-01 … API-USR-08 |
| Tables | T-users, T-addresses, T-notification_prefs, T-consents, T-data_requests, T-content_pages |
| Jobs | JOB-18 DataRetentionJob, JOB-19 AccountDeletionJob |
| Config | CFG-24 (retention) |

---

## 2. Business Rules

### 2.1 Policy Acceptance
1. At sign-up, user must accept **current versions** of T&C, Privacy, Cancellation & Refund, and Restricted Goods policies.
2. System stores `version + timestamp + IP/device` (LC-03).
3. When new policy version published (WS-ADM-20), users must re-accept at next login.

### 2.2 Location Consent (LC-01)
1. Stored per driver/device.
2. Tracking APIs reject pings if consent missing.

### 2.3 Account Deletion (LC-04)
1. 7-day cooling-off period.
2. JOB-19 anonymises PII (name → "Deleted user", phone hashed).
3. Invoices and trip records kept as law requires (LC-10).
4. Deletion blocked while trip, escrow, or claim active.

### 2.4 Data Requests (LC-05)
1. Access (export JSON/PDF) or correction.
2. 30-day SLA, tracked in T-data_requests.

### 2.5 Legal Content
1. Grievance officer details from T-content_pages (LC-11).
2. Legal texts stored per language (LC-12).

### 2.6 Owner-Driver Self-Mode ("I drive this vehicle myself")
1. An authenticated `OWNER` can enable **"I drive this vehicle myself"** without creating a second phone account (`users.phone` stays strictly `UNIQUE`).
2. Reuses the same `users` row, grants `DRIVER` alongside `OWNER` in `user_roles`, creates the 1:1 `drivers` profile (if not already present), and creates an `ACTIVE` self-relationship (`is_self_driver = TRUE`) in `owner_driver_relationships`.
3. Driver KYC (`DL` verification) is still required before active trip dispatch.

---

## 3. Class Diagram

```
com.transtrack.core.profile/
├── api/
│   ├── UserProfileController.java
│   ├── dto/
│   │   ├── ProfileResponse.java
│   │   ├── UpdateProfileRequest.java
│   │   ├── AddressRequest.java
│   │   ├── AddressResponse.java
│   │   ├── NotificationPrefsRequest.java
│   │   ├── NotificationPrefsResponse.java
│   │   ├── ConsentRequest.java
│   │   ├── ConsentResponse.java
│   │   ├── DataRequestRequest.java
│   │   ├── DataRequestResponse.java
│   │   ├── DeleteAccountRequest.java
│   │   └── LegalContentResponse.java
│   └── OpenAPI annotations
├── application/
│   ├── GetProfileUseCase.java
│   ├── UpdateProfileUseCase.java
│   ├── ManageAddressesUseCase.java
│   ├── UpdateNotificationPrefsUseCase.java
│   ├── ManageConsentsUseCase.java
│   ├── HandleDataRequestUseCase.java
│   ├── DeleteAccountUseCase.java
│   └── GetLegalContentUseCase.java
├── domain/
│   ├── UserProfile.java (Entity projection)
│   ├── Address.java (Entity)
│   ├── NotificationPreference.java (Entity)
│   ├── Consent.java (Entity)
│   ├── DataRequest.java (Entity)
│   ├── DataRequestType.java (Enum: ACCESS, CORRECTION, ERASURE)
│   ├── DataRequestStatus.java (Enum: PENDING, IN_PROGRESS, COMPLETED, REJECTED)
│   ├── ContentPage.java (Entity)
│   ├── ConsentType.java (Enum: TERMS, PRIVACY, CANCELLATION, RESTRICTED_GOODS, LOCATION, MARKETING)
│   └── DeletionPolicy.java (Domain service)
├── infrastructure/
│   ├── UserRepository.java (JPA)
│   ├── AddressRepository.java (JPA)
│   ├── NotificationPreferenceRepository.java (JPA)
│   ├── ConsentRepository.java (JPA)
│   ├── DataRequestRepository.java (JPA)
│   ├── ContentPageRepository.java (JPA)
│   └── AnonymizationService.java
├── events/
│   └── (none - profile changes are not event-driven)
├── jobs/
│   ├── DataRetentionJob.java
│   └── AccountDeletionJob.java
└── package-info.java (@ApplicationModule)
```

---

## 4. API Specifications

### 4.1 API-USR-01: Get Current User
```yaml
api_id: API-USR-01
name: Get Current User Profile
method: GET
path: /api/v1/me
roles: [CUSTOMER, OWNER, DRIVER, BIZ_ADMIN, BIZ_BOOKER, BIZ_APPROVER, BIZ_FINANCE, BIZ_VIEWER, ADMIN_SUPER, ADMIN_OPS, ADMIN_FINANCE, ADMIN_SUPPORT, PARTNER_API]
headers: { Authorization: Bearer <jwt> }
request_body: {}
validations:
  - user authenticated
effects:
  - return user with roles, flags, policy acceptance status
response_200: { userId, phone, name, email, photoUrl, language, roles, companyId, policyAccepted, consents, serverTime }
errors: []
requirements: [FR-04]
```

### 4.2 API-USR-02: Update Profile
```yaml
api_id: API-USR-02
name: Update Profile
method: PUT
path: /api/v1/me
roles: [CUSTOMER, OWNER, DRIVER, BIZ_ADMIN, BIZ_BOOKER, BIZ_APPROVER, BIZ_FINANCE, BIZ_VIEWER, ADMIN_SUPER, ADMIN_OPS, ADMIN_FINANCE, ADMIN_SUPPORT]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  name: string (optional, max 100)
  language: string (optional, ISO 639-1)
  autoListReturnLoad: boolean (optional, OWNER only)
  homeBasePoint: {lat, lng} (optional, OWNER only)
  defaultRadiusKm: integer (optional, OWNER only)
  payoutFrequency: enum [DAILY, WEEKLY] (optional, OWNER only)
validations:
  - language supported
  - owner-only fields only for OWNER role
effects:
  - update T-users and T-owner_settings
response_200: { userId, name, language, ownerSettings, serverTime }
errors: [ERR-VALIDATION, ERR-ACCESS-NOT_OWNER]
requirements: [FR-04, FR-07, FR-118]
```

### 4.3 API-USR-03: Manage Addresses
```yaml
api_id: API-USR-03
name: Manage Saved Addresses
method: GET/POST/PUT/DELETE
path: /api/v1/me/addresses
roles: [CUSTOMER, OWNER, DRIVER, BIZ_ADMIN, BIZ_BOOKER, BIZ_APPROVER, BIZ_FINANCE, BIZ_VIEWER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> (for write) }
request_body (POST/PUT):
  label: string (required, e.g., HOME, WAREHOUSE)
  addressText: string (required)
  point: {lat, lng} (required)
  contactName: string (optional)
  contactPhone: string (optional)
validations:
  - point within serviceable area
  - max 20 addresses per user
effects:
  - CRUD on T-addresses
response_200: { addressId, label, addressText, point, contactName, contactPhone }
errors: [ERR-VALIDATION, ERR-ACCESS-NOT_OWNER]
requirements: [FR-04, FR-19]
```

### 4.4 API-USR-04: Notification Preferences
```yaml
api_id: API-USR-04
name: Get/Update Notification Preferences
method: GET/PUT
path: /api/v1/me/notification-preferences
roles: [CUSTOMER, OWNER, DRIVER, BIZ_ADMIN, BIZ_BOOKER, BIZ_APPROVER, BIZ_FINANCE, BIZ_VIEWER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> (for PUT) }
request_body (PUT):
  preferences: array of { type: string, channel: enum [PUSH, SMS, WHATSAPP, EMAIL], enabled: boolean }
validations:
  - critical types (request, OTP, SOS, payment) cannot be disabled
  - channel must be valid for type
effects:
  - update T-notification_prefs
response_200: { preferences: [...] }
errors: [ERR-VALIDATION]
requirements: [FR-66]
```

### 4.5 API-USR-05: Device Registration
```yaml
api_id: API-USR-05
name: Register/Unregister Device
method: POST/DELETE
path: /api/v1/me/devices
roles: [CUSTOMER, OWNER, DRIVER, BIZ_ADMIN, BIZ_BOOKER, BIZ_APPROVER, BIZ_FINANCE, BIZ_VIEWER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body (POST):
  platform: enum [ANDROID, IOS]
  app: enum [CUSTOMER, OWNER, DRIVER]
  fcmToken: string
  appVersion: string
validations:
  - fcmToken format valid
effects:
  - upsert T-devices
response_200: { deviceId, registered: true }
errors: [ERR-VALIDATION]
requirements: [FR-63]
```

### 4.6 API-USR-06: Account Deletion Request
```yaml
api_id: API-USR-06
name: Request Account Deletion
method: DELETE
path: /api/v1/me
roles: [CUSTOMER, OWNER, DRIVER, BIZ_ADMIN, BIZ_BOOKER, BIZ_APPROVER, BIZ_FINANCE, BIZ_VIEWER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  reason: string (optional)
validations:
  - no active trip, escrow, or claim
effects:
  - create T-data_requests with type=ERASURE, status=PENDING, due_at=now+7d
  - schedule JOB-19 for execution after cooling-off
response_200: { requestId, status: PENDING, coolingOffEndsAt, serverTime }
errors: [ERR-VALIDATION, ERR-ACCESS-NOT_OWNER]
requirements: [LC-04]
```

### 4.7 API-USR-07: Consents & Policy Acceptance
```yaml
api_id: API-USR-07
name: Manage Consents
method: GET/POST
path: /api/v1/me/consents
roles: [CUSTOMER, OWNER, DRIVER, BIZ_ADMIN, BIZ_BOOKER, BIZ_APPROVER, BIZ_FINANCE, BIZ_VIEWER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> (for POST) }
request_body (POST):
  consentType: enum [TERMS, PRIVACY, CANCELLATION, RESTRICTED_GOODS, LOCATION, MARKETING]
  policyVersion: string
  accepted: boolean
  device: string (optional)
  ip: string (optional)
validations:
  - policyVersion must be current for acceptance
  - LOCATION consent required for driver duty
effects:
  - upsert T-consents
  - if LOCATION=false and role=DRIVER → disable duty
response_200: { consents: [...] }
errors: [ERR-VALIDATION]
requirements: [LC-01, LC-03]
```

### 4.8 API-USR-08: Data Access/Correction Request
```yaml
api_id: API-USR-08
name: Data Access or Correction Request
method: POST
path: /api/v1/me/data-requests
roles: [CUSTOMER, OWNER, DRIVER, BIZ_ADMIN, BIZ_BOOKER, BIZ_APPROVER, BIZ_FINANCE, BIZ_VIEWER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  type: enum [ACCESS, CORRECTION]
  details: string (for CORRECTION)
validations:
  - type valid
effects:
  - create T-data_requests with due_at=now+30d
  - schedule JOB-23 for SLA monitoring
response_200: { requestId, type, status: PENDING, dueAt, serverTime }
errors: [ERR-VALIDATION]
requirements: [LC-05]
```

---

## 5. Database Schema (DDL)

```sql
-- V06__profile_addresses.sql
CREATE TABLE addresses (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    label           varchar(50) NOT NULL,
    address_text    text NOT NULL,
    point           geography(Point, 4326) NOT NULL,
    contact_name    varchar(100),
    contact_phone   varchar(20),
    version         integer NOT NULL DEFAULT 0,
    created_at      timestamptz NOT NULL DEFAULT now(),
    updated_at      timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_addresses_user ON addresses(user_id);
CREATE INDEX ix_addresses_point ON addresses USING GIST(point);

-- V07__profile_notification_prefs.sql
CREATE TABLE notification_prefs (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    type            varchar(50) NOT NULL,
    channel         varchar(20) NOT NULL,
    enabled         boolean NOT NULL DEFAULT true,
    version         integer NOT NULL DEFAULT 0,
    created_at      timestamptz NOT NULL DEFAULT now(),
    updated_at      timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_notif_prefs_unique ON notification_prefs(user_id, type, channel);

-- V08__profile_consents.sql
CREATE TABLE consents (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    consent_type    varchar(30) NOT NULL,
    policy_version  varchar(20) NOT NULL,
    accepted_at     timestamptz,
    device          varchar(100),
    ip              inet,
    version         integer NOT NULL DEFAULT 0,
    created_at      timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_consents_user ON consents(user_id);
CREATE UNIQUE INDEX ux_consents_unique ON consents(user_id, consent_type, policy_version);

-- V09__profile_data_requests.sql
CREATE TABLE data_requests (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    type            varchar(20) NOT NULL,
    status          varchar(20) NOT NULL DEFAULT 'PENDING',
    details         text,
    due_at          timestamptz NOT NULL,
    result_file_id  uuid,
    version         integer NOT NULL DEFAULT 0,
    created_at      timestamptz NOT NULL DEFAULT now(),
    updated_at      timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_data_requests_user ON data_requests(user_id);
CREATE INDEX ix_data_requests_due ON data_requests(due_at) WHERE status IN ('PENDING', 'IN_PROGRESS');

-- V10__profile_content_pages.sql
CREATE TABLE content_pages (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    key             varchar(50) NOT NULL,
    language        varchar(10) NOT NULL,
    version         varchar(20) NOT NULL,
    body            text NOT NULL,
    published_at    timestamptz,
    version_num     integer NOT NULL DEFAULT 0,
    created_at      timestamptz NOT NULL DEFAULT now(),
    updated_at      timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_content_unique ON content_pages(key, language, version);
```

---

## 6. Jobs

### JOB-18: DataRetentionJob
- **Schedule**: Daily 02:00
- **Action**: Purge/anonymize data past retention (CFG-24)
  - Location history: 12 months (Timescale retention policy handles)
  - Financial records: 8 years
  - KYC: active account + legal period
  - Soft-deleted users: anonymize after legal hold

### JOB-19: AccountDeletionJob
- **Schedule**: Daily 03:00
- **Action**: Execute approved deletions after 7-day cooling-off
  - Check T-data_requests where type=ERASURE and due_at passed
  - Verify no active trip/escrow/claim
  - Anonymize: name="Deleted user", phone=hash(phone), email=null
  - Keep invoices, trip records, audit logs
  - Mark user status=DELETED, set deleted_at

### JOB-23: DataRequestSlaJob
- **Schedule**: Daily 04:00
- **Action**: Escalate DPDP requests near due date (LC-05)
  - Find requests where due_at < now+3d and status != COMPLETED
  - Alert admin + grievance officer

---

## 7. Configuration Parameters

| CFG Key | Default | Scope | Description |
|---------|---------|-------|-------------|
| CFG-24.retention.locationMonths | 12 | Global | Location history retention |
| CFG-24.retention.financialYears | 8 | Global | Financial records retention |
| CFG-24.retention.kycMonthsAfterClose | 12 | Global | KYC retention after account close |

---

## 8. Sequence Diagrams

### 8.1 Account Deletion Flow
```mermaid
sequenceDiagram
    actor U as User
    participant FE as Frontend
    participant API as UserProfileController
    participant DR as DataRequestRepository
    participant ADJ as AccountDeletionJob
    participant DB as Database
    
    U->>FE: Request account deletion
    FE->>API: DELETE /me {reason}
    API->>DR: Create data_request (ERASURE, due=now+7d)
    API-->>FE: {requestId, coolingOffEndsAt}
    Note over ADJ: Daily run
    ADJ->>DR: Find due ERASURE requests
    ADJ->>DB: Check no active trip/escrow/claim
    ADJ->>DB: Anonymize user (name, phone, email)
    ADJ->>DR: Update status=COMPLETED
    ADJ->>DB: Set user.status=DELETED, deleted_at=now
```

### 8.2 Policy Re-acceptance Flow
```mermaid
sequenceDiagram
    actor U as User
    participant FE as Frontend
    participant API as UserProfileController
    participant CP as ContentPageRepository
    participant CS as ConsentRepository
    
    U->>FE: Login
    FE->>API: POST /auth/otp/verify
    API-->>FE: {accessToken, policyAccepted: false}
    FE->>U: Show policy acceptance screen (current version from CP)
    U->>FE: Accept all policies
    FE->>API: POST /me/consents (for each policy)
    API->>CS: Store consent with version+timestamp+IP
    API-->>FE: Success
    FE->>U: Allow app access
```

---

## 9. Security Considerations

1. **PII Protection**: Phone, email masked in API responses for non-owners.
2. **Consent Audit**: Every consent view logged (LC-06).
3. **Data Export**: Access requests generate encrypted PDF/JSON; download URL expires in 1 hour.
4. **Deletion Safety**: Cooling-off + active resource check prevents accidental loss.

---

## 10. Test Cases

| Test ID | Scenario | Expected |
|---------|----------|----------|
| TC-M02-01 | Get profile with roles | 200 + user data |
| TC-M02-02 | Update profile (name, language) | 200 + updated |
| TC-M02-03 | Update owner settings (non-owner) | 403 ERR-ACCESS-NOT_OWNER |
| TC-M02-04 | Add address (valid) | 200 + address |
| TC-M02-05 | Add address (21st) | 400 ERR-VALIDATION |
| TC-M02-06 | Disable critical notification | 400 ERR-VALIDATION |
| TC-M02-07 | Register device (FCM) | 200 + deviceId |
| TC-M02-08 | Request deletion (active trip) | 400 ERR-VALIDATION |
| TC-M02-09 | Request deletion (eligible) | 200 + requestId, coolingOffEndsAt |
| TC-M02-10 | Accept policy (old version) | 400 ERR-VALIDATION |
| TC-M02-11 | Data access request | 200 + requestId, dueAt |
| TC-M02-12 | JOB-19 executes deletion | User anonymized, status=DELETED |
| TC-M02-13 | Location consent off → duty blocked | 403 on duty API |

---

## 11. Traceability

| Requirement | API | Table | Job | Test |
|-------------|-----|-------|-----|------|
| FR-04 | API-USR-01, 02, 03 | T-users, T-addresses | - | TC-M02-01 to 05 |
| FR-07 | API-USR-02 | T-users | - | TC-M02-02 |
| FR-19 | API-USR-03 | T-addresses | - | TC-M02-04, 05 |
| FR-66 | API-USR-04 | T-notification_prefs | - | TC-M02-06 |
| LC-01 | API-USR-07 | T-consents | - | TC-M02-13 |
| LC-03 | API-USR-07 | T-consents, T-content_pages | - | TC-M02-10 |
| LC-04 | API-USR-06 | T-data_requests, T-users | JOB-19 | TC-M02-08, 09, 12 |
| LC-05 | API-USR-08 | T-data_requests | JOB-23 | TC-M02-11 |
| LC-10 | - | - | JOB-18 | - |
| LC-11 | - | T-content_pages | - | - |
| LC-12 | - | T-content_pages | - | - |