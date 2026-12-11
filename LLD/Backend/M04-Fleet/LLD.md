# LLD: M04 Fleet (Vehicles & Drivers) Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | M04 |
| Module Name | Fleet (Vehicles & Drivers) |
| Purpose | Owners manage vehicles, drivers, links between them, vehicle status and maintenance; telematics devices |
| Requirements | FR-12, FR-13, FR-14, FR-15, FR-16, FR-17, FR-100 |
| Web Screens | WS-OWN-02, WS-OWN-03, WS-OWN-04, WS-ADM-04 |
| APIs | API-FLT-01 … API-FLT-07, API-MST-01, API-TRK-08 |
| Tables | T-vehicles, T-drivers, T-vehicle_driver_links, T-maintenance_logs, T-telematics_devices, T-bulk_jobs |
| Events | EVT-04 VehicleStatusChanged |
| Errors | ERR-FLT-DUPLICATE_VEHICLE, ERR-FLT-VEHICLE_IN_USE |

---

## 2. Business Rules

### 2.1 Vehicle Onboarding, 6-Point Availability Validation & Race-Condition Rules
1. **Strict `ADMIN_OPS` Onboarding:** Only `ADMIN_OPS` (created by `ADMIN_SUPER`) registers Vehicles (`POST /api/v1/admin/ops/vehicles`) under an onboarded `OWNER` and uploads all 5 compliance documents (**RC, Insurance, Permit, Fitness, PUC**) to MinIO. `ADMIN_SUPER` does not add or approve vehicles.
2. **Unique Registration:** Vehicle number is **unique across the platform** (FR-165). Category (FR-13) and body type come from Master Data (`M05`); capacity in kg and m³ (`> 0`).
3. **Initial State:** Newly registered vehicles always start as `status = 'UNAVAILABLE'` (hidden from Customers).
4. **6-Point Vehicle Availability Validation (`Make Available`):** When the owning `OWNER` clicks **Make Available** (`PATCH /api/v1/vehicles/{vehicleId}/availability`), the backend rechecks under `@Transactional` + `@Version`:
   - **RC, Insurance, Permit, Fitness, and PUC** are `APPROVED` and non-expired (`expires_at >= CURRENT_DATE`).
   - **Active Driver** is linked to the vehicle (`vehicle_driver_links.status = 'ACTIVE'` backed by `owner_driver_relationships.status = 'ACTIVE'`).
   - **Driver KYC** is `APPROVED` (not `SUSPENDED` / `EXPIRED`) with valid non-expired `license_expiry`.
   - **Current vehicle location** (`availableLocation`) is available.
   - **`FTL` / `PTL` selection** is provided.
   - **Freight rate and capacity** (`priceModel`, `priceAmount`, `capacityKg`, `capacityM3`) are configured.
   If all 6 checks pass, the backend publishes or activates the Customer listing (`ACTIVE`); otherwise it returns `422 Unprocessable Entity` with a structured **`missingRequirements[]`** list detailing every unmet item.
5. **Booking & Availability Race-Condition Handling (`FTL` vs `PTL`):**
   - Uses `@Transactional`, row locks (`SELECT ... FOR UPDATE`), and JPA `@Version`, **rechecking vehicle & listing status before every critical transition**.
   - **For `FTL`:** Blocks `UNAVAILABLE` transition while `BOOKED` or `ON_TRIP` (`409 ERR-FLT-VEHICLE_IN_USE`), and hides the `FTL` listing automatically once `BOOKED`.
   - **For `PTL`:** When active partial shipments exist, toggling `Unavailable` **pauses new bookings** (`listings.status = 'PAUSED'`) while allowing existing accepted shipments/trips to finish cleanly.

### 2.2 Driver Onboarding, Multi-Owner Consent & Assignment Rules (12 Core Invariants)
1. **`users.phone` UNIQUE:** Never create duplicate user accounts.
2. **New Phone Number:** When `OWNER` adds a driver whose phone does not exist in `users`, transactionally create `users` + `DRIVER` in `user_roles` + 1:1 `drivers` (Driver Profile) + `owner_driver_relationships`.
3. **Existing Phone Number:** When the phone already exists in `users`, do not create a duplicate user; send an OTP / Driver App invitation (`owner_driver_relationships.status = 'INVITED'`).
4. **Explicit Driver Consent:** Link the Driver to a new Owner (`status = 'ACTIVE'`) **only after explicit Driver acceptance** via OTP / Driver App.
5. **Owner-Driver ("I drive this vehicle myself"):** Reuses the Owner's same `users` account (`OWNER` + `DRIVER` roles), ensures 1:1 `drivers` profile exists, and creates an `ACTIVE` self-relationship (`is_self_driver = TRUE`).
6. **Multiple Owners Supported:** One Driver (`drivers` profile) can work with **multiple Owners** through separate accepted rows in `owner_driver_relationships` (`UNIQUE (owner_id, driver_id)`).
7. **Active Trip Check:** Block new relationship activation (and block vehicle assignment) if the Driver is currently `ON_TRIP` for another Owner.
8. **Vehicle Assignment Eligibility:** Allow assignment in `vehicle_driver_links` **only** when `owner_driver_relationships.status = 'ACTIVE'` for the caller `owner_id` AND the Driver is eligible (valid non-expired DL, not `ON_TRIP`).
9. **Mandatory KYC Gate:** Driver must complete KYC (`drivers.kyc_status = 'VERIFIED'`) before trip/active listing assignment.
10. **4-Table Normalized Schema:** Separate records for `users` (Account), `drivers` (1:1 Driver Profile), `owner_driver_relationships` (M:N Owner-Driver Relationship), and `vehicle_driver_links` (Vehicle-Driver Assignment).
11. **Strict Owner Security Isolation:** Owners are strictly prevented from reading, modifying, or transferring another Owner's `owner_driver_relationships` or `vehicle_driver_links` (`owner_id == currentUser.id`).
12. **Concurrency & Locking:** Use `@Transactional`, `SELECT ... FOR UPDATE` on `drivers` and `vehicles`, JPA `@Version`, and partial unique indexes (`WHERE status = 'ACTIVE'`) on `vehicle_driver_links(vehicle_id)` and `vehicle_driver_links(driver_id)` to prevent duplicate or simultaneous assignments.

### 2.3 Bulk Upload (W17)
1. Excel template → async job (T-bulk_jobs) → result file with row errors.

### 2.4 Maintenance & Telematics
1. Maintenance log & service reminders (FR-16, Phase 3).
2. Telematics (FR-17): device pings received at API-TRK-08, mapped to vehicle via T-telematics_devices.

---

## 3. Class Diagram

```
com.transtrack.core.fleet/
├── api/
│   ├── FleetController.java
│   ├── dto/
│   │   ├── VehicleRequest.java
│   │   ├── VehicleResponse.java
│   │   ├── DriverRequest.java
│   │   ├── DriverResponse.java
│   │   ├── VehicleStatusRequest.java
│   │   ├── MaintenanceLogRequest.java
│   │   ├── BulkUploadRequest.java
│   │   └── BulkJobResponse.java
│   └── OpenAPI annotations
├── application/
│   ├── CreateVehicleUseCase.java
│   ├── UpdateVehicleUseCase.java
│   ├── DeactivateVehicleUseCase.java
│   ├── InviteDriverUseCase.java
│   ├── LinkDriverToVehicleUseCase.java
│   ├── UpdateVehicleStatusUseCase.java
│   ├── AddMaintenanceLogUseCase.java
│   ├── BulkUploadVehiclesUseCase.java
│   └── RegisterTelematicsDeviceUseCase.java
├── domain/
│   ├── Vehicle.java (Entity)
│   ├── VehicleCategory.java (Enum: TWO_WHEELER, MINI_TRUCK, PICKUP, LCV, HCV, TRAILER, CONTAINER)
│   ├── BodyType.java (Enum: OPEN, CLOSED, CONTAINER, REFRIGERATED)
│   ├── VehicleStatus.java (Enum: AVAILABLE, LISTED, BOOKED, ON_TRIP, AVAILABLE_FOR_RETURN_LOAD, UNDER_MAINTENANCE, INACTIVE)
│   ├── Driver.java (Entity)
│   ├── VehicleDriverLink.java (Entity)
│   ├── MaintenanceLog.java (Entity)
│   ├── TelematicsDevice.java (Entity)
│   ├── BulkJob.java (Entity)
│   ├── FleetPolicy.java (Domain service for status transitions)
│   └── VehicleStatusMachine.java (State machine)
├── infrastructure/
│   ├── VehicleRepository.java (JPA)
│   ├── DriverRepository.java (JPA)
│   ├── VehicleDriverLinkRepository.java (JPA)
│   ├── MaintenanceLogRepository.java (JPA)
│   ├── TelematicsDeviceRepository.java (JPA)
│   ├── BulkJobRepository.java (JPA)
│   └── BulkUploadProcessor.java (async)
├── events/
│   └── VehicleStatusChangedEvent.java
├── jobs/
│   └── (none - status changes event-driven)
└── package-info.java (@ApplicationModule)
```

---

## 4. API Specifications

### 4.1 API-FLT-01: List Owner Vehicles / Admin Ops Add Vehicle
```yaml
api_id: API-FLT-01
name: Admin Ops Register Vehicle & Docs / Owner List Vehicles
method: GET (/api/v1/vehicles [OWNER]) / POST (/api/v1/admin/ops/vehicles [ADMIN_OPS])
roles: [ADMIN_OPS for POST, OWNER for GET]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> (POST) }
request_body (POST by ADMIN_OPS):
  ownerId: uuid (required, onboarded OWNER)
  regNumber: string (required, unique)
  category: string (master data code)
  bodyType: string (master data code)
  capacityKg: integer (required, > 0)
  capacityM3: number (required, > 0)
  homeBaseLat: number (required)
  homeBaseLng: number (required)
  complianceDocFileIds: array of uuid (RC, INSURANCE, PERMIT, FITNESS, PUC in MinIO)
validations:
  - caller has ADMIN_OPS role (ADMIN_SUPER and OWNER cannot call POST)
  - regNumber unique across platform (ERR-FLT-DUPLICATE_VEHICLE)
  - required compliance documents attached
effects:
  - create Vehicle with status=UNAVAILABLE, is_verified=TRUE, created_by_ops_id=caller
  - link compliance documents in kyc_documents
response_200: GET: { vehicles: [...] } / POST: { vehicleId, status: UNAVAILABLE, isVerified: true, serverTime }
errors: [ERR-FLT-DUPLICATE_VEHICLE, ERR-VALIDATION, ERR-AUTH-ROLE_NOT_ALLOWED]
requirements: [FR-12]
```

### 4.1b API-FLT-01B: Owner Toggle Vehicle Available / Unavailable
```yaml
api_id: API-FLT-01B
name: Toggle Vehicle Availability for Customers (6-Point Validation)
method: PATCH
path: /api/v1/vehicles/{vehicleId}/availability
roles: [OWNER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  available: boolean (required)
  loadType: enum [FTL, PTL] (required when available=true)
  priceModel: enum [PER_TRIP, PER_TON, PER_KM, PER_PACKAGE] (required when available=true)
  priceAmount: number (required when available=true)
  capacityKg: integer (optional, defaults to vehicle.capacity_kg)
  capacityM3: number (optional, defaults to vehicle.capacity_m3)
  availableLocation: { lat, lng } (required when available=true)
validations:
  - vehicle.owner_id == caller
  - recheck status under SELECT ... FOR UPDATE + @Version
  - if available=true (6-point check, returns all missingRequirements[] on 422):
      1. RC, INSURANCE, PERMIT, FITNESS, PUC are APPROVED and non-expired
      2. ACTIVE driver linked in vehicle_driver_links (with ACTIVE owner_driver_relationships)
      3. Driver KYC is APPROVED (not SUSPENDED/EXPIRED) and license_expiry > today
      4. availableLocation provided
      5. loadType (FTL/PTL) provided
      6. priceModel, priceAmount, and capacities configured
  - if available=false:
      - FTL: reject with 409 ERR-FLT-VEHICLE_IN_USE if status in [BOOKED, ON_TRIP]
      - PTL: pause active listing (PAUSED) to stop new bookings while allowing existing shipments to finish
effects:
  - transition UNAVAILABLE <-> AVAILABLE/LISTED and publish/activate or pause M06 Customer listing
response_200: { vehicleId, status, listingStatus, visibleToCustomers: boolean, serverTime }
response_422: { code: "ERR-FLT-AVAILABILITY_REQUIREMENTS_MISSING", message: "...", missingRequirements: ["FITNESS_EXPIRED", "DRIVER_KYC_NOT_APPROVED", ...], traceId: "..." }
errors: [ERR-ACCESS-NOT_OWNER, ERR-FLT-AVAILABILITY_REQUIREMENTS_MISSING, ERR-FLT-VEHICLE_IN_USE]
```

### 4.2 API-FLT-02: View/Edit/Deactivate Vehicle
```yaml
api_id: API-FLT-02
name: View / Edit / Deactivate Vehicle
method: GET/PUT/DELETE
path: /api/v1/vehicles/{vehicleId}
roles: [OWNER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> (PUT/DELETE) }
request_body (PUT):
  category: enum (optional)
  bodyType: enum (optional)
  capacityKg: integer (optional)
  capacityM3: number (optional)
  photos: array of fileId (optional)
validations:
  - vehicle belongs to caller
  - DELETE: status not BOOKED or ON_TRIP (ERR-FLT-VEHICLE_IN_USE)
  - PUT: if status=LISTED/BOOKED/ON_TRIP, only photos editable
effects:
  - GET: return vehicle with documents, driver link, status
  - PUT: update allowed fields
  - DELETE: set status=INACTIVE, publish EVT-04
response_200: { vehicleId, ... }
errors: [ERR-FLT-VEHICLE_IN_USE, ERR-ACCESS-NOT_OWNER, ERR-VALIDATION]
requirements: [FR-12]
```

### 4.3 API-FLT-03: Owner Create / Invite Driver & Accept Relationship
```yaml
api_id: API-FLT-03
name: Owner Create/Invite Driver & Driver Consent Acceptance
method: GET (/api/v1/drivers [OWNER]) / POST (/api/v1/drivers [OWNER]) / POST (/api/v1/drivers/relationships/{id}/accept [DRIVER])
roles: [OWNER, DRIVER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> (POST) }
request_body (POST /api/v1/drivers):
  selfDriver: boolean (optional, "I drive this vehicle myself")
  phone: string (required unless selfDriver=true; users.phone UNIQUE enforced)
  fullName: string (required for new phone)
  licenseNumber: string (required if driver profile does not yet exist, unique)
  licenseExpiry: date (optional)
validations:
  - OWNER isolation: GET only returns drivers linked in owner_driver_relationships for caller owner_id
  - no duplicate (owner_id, driver_id) relationship
  - when accepting relationship: block with 409 ERR-FLT-DRIVER_ON_TRIP if driver is currently ON_TRIP for another Owner
effects:
  - if selfDriver=true: reuse caller's User account, add DRIVER in user_roles, ensure 1:1 drivers profile, create ACTIVE owner_driver_relationships (is_self_driver=true)
  - if new phone: create User + DRIVER role + 1:1 drivers profile + owner_driver_relationships (INVITED -> consent OTP/App)
  - if existing phone: do NOT duplicate User; ensure 1:1 drivers profile (or create on accept), create owner_driver_relationships (status=INVITED), send OTP/Driver App invite; transition to ACTIVE only after explicit Driver acceptance
response_200: GET: { drivers: [...] } / POST: { driverId, relationshipId, relationshipStatus, serverTime }
errors: [ERR-VALIDATION, ERR-FLT-LICENSE_EXISTS, ERR-FLT-DRIVER_ON_TRIP, ERR-ACCESS-NOT_OWNER]
requirements: [FR-14]
```

### 4.4 API-FLT-04: Assign Driver to Vehicle
```yaml
api_id: API-FLT-04
name: Assign Driver to Vehicle (Concurrency-Locked)
method: POST
path: /api/v1/vehicles/{vehicleId}/driver-links
roles: [OWNER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  driverId: uuid (required)
  fromDate: date (required)
  toDate: date (optional)
validations:
  - vehicle.owner_id == caller (strict Owner isolation)
  - owner_driver_relationships(caller, driverId) exists AND status == 'ACTIVE' (else 403/422)
  - drivers.kyc_status == 'VERIFIED' AND non-expired license (else 422 ERR-KYC-NOT_VERIFIED)
  - driver is not ON_TRIP or ACTIVE on another vehicle (SELECT ... FOR UPDATE + partial UNIQUE index WHERE status='ACTIVE')
effects:
  - transactionally lock vehicle & driver rows (SELECT ... FOR UPDATE + @Version)
  - insert ACTIVE row into vehicle_driver_links (owner_id=caller, relationship_id)
response_200: { linkId, vehicleId, driverId, status: ACTIVE, fromDate, toDate, serverTime }
errors: [ERR-ACCESS-NOT_OWNER, ERR-KYC-NOT_VERIFIED, ERR-FLT-DRIVER_IN_USE, ERR-FLT-VEHICLE_IN_USE, ERR-VALIDATION]
requirements: [FR-14]
```

### 4.5 API-FLT-05: Vehicle Status (Manual)
```yaml
api_id: API-FLT-05
name: Set Vehicle Maintenance/Inactive
method: PUT
path: /api/v1/vehicles/{vehicleId}/status
roles: [OWNER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  status: enum [UNDER_MAINTENANCE, INACTIVE]
validations:
  - vehicle belongs to caller
  - current status allows transition (only from AVAILABLE/LISTED)
  - not BOOKED/ON_TRIP
effects:
  - update status
  - if was LISTED → pause active listings (M06)
  - publish EVT-04
response_200: { vehicleId, status, serverTime }
errors: [ERR-FLT-VEHICLE_IN_USE, ERR-ACCESS-NOT_OWNER, ERR-VALIDATION]
requirements: [FR-15]
```

### 4.6 API-FLT-06: Bulk Upload
```yaml
api_id: API-FLT-06
name: Bulk Upload Vehicles/Drivers
method: POST
path: /api/v1/vehicles/bulk
roles: [OWNER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  fileId: uuid (from API-FILE-01, category=BULK)
  type: enum [VEHICLES, DRIVERS]
validations:
  - file exists and is Excel
effects:
  - create T-bulk_jobs record
  - async process: parse, validate each row, create/update
  - generate result file with errors
  - update job status
response_200: { jobId, status: PROCESSING, serverTime }
errors: [ERR-VALIDATION]
requirements: [W17]
```

### 4.7 API-FLT-07: Maintenance Log
```yaml
api_id: API-FLT-07
name: Maintenance Log
method: GET/POST
path: /api/v1/vehicles/{vehicleId}/maintenance
roles: [OWNER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> (POST) }
request_body (POST):
  type: enum [SERVICE, REPAIR, INSPECTION, TYRE, BATTERY, OTHER]
  date: date (required)
  odometer: integer (optional)
  cost: number (optional)
  nextDueDate: date (optional)
  notes: string (optional)
  receiptFileId: uuid (optional)
validations:
  - vehicle belongs to caller
effects:
  - create T-maintenance_logs
  - if nextDueDate → schedule reminder (Phase 3)
response_200: GET: { logs: [...] } / POST: { logId, serverTime }
errors: [ERR-ACCESS-NOT_OWNER, ERR-VALIDATION]
requirements: [FR-16]
```

---

## 5. Database Schema (DDL)

```sql
-- Aligned with V002__fleet_drivers_vehicles.sql (4-Table Normalized Driver & Fleet Design)
CREATE TABLE drivers (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id             uuid NOT NULL UNIQUE REFERENCES users(id) ON DELETE CASCADE,
    license_number      varchar(50) NOT NULL UNIQUE,
    license_expiry      date,
    kyc_status          varchar(20) NOT NULL DEFAULT 'PENDING',
    rating              numeric(3,2) NOT NULL DEFAULT 5.00,
    version             bigint NOT NULL DEFAULT 0,
    created_at          timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE owner_driver_relationships (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    owner_id            uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    driver_id           uuid NOT NULL REFERENCES drivers(id) ON DELETE CASCADE,
    is_self_driver      boolean NOT NULL DEFAULT false,
    status              varchar(20) NOT NULL DEFAULT 'INVITED', -- INVITED | ACTIVE | SUSPENDED | ENDED
    invited_at          timestamptz NOT NULL DEFAULT now(),
    accepted_at         timestamptz,
    ended_at            timestamptz,
    version             bigint NOT NULL DEFAULT 0,
    UNIQUE (owner_id, driver_id)
);

CREATE TABLE vehicles (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    owner_id            uuid NOT NULL REFERENCES users(id),
    created_by_ops_id   uuid REFERENCES users(id),
    registration_no     varchar(30) NOT NULL UNIQUE,
    category_code       varchar(40) NOT NULL,
    body_type_code      varchar(40) NOT NULL,
    capacity_kg         integer NOT NULL CHECK (capacity_kg > 0),
    capacity_m3         numeric(8,2) NOT NULL CHECK (capacity_m3 > 0),
    home_base_point     geography(Point, 4326) NOT NULL,
    status              varchar(35) NOT NULL DEFAULT 'UNAVAILABLE',
    is_verified         boolean NOT NULL DEFAULT true,
    version             bigint NOT NULL DEFAULT 0,
    updated_at          timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE vehicle_driver_links (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    vehicle_id          uuid NOT NULL REFERENCES vehicles(id) ON DELETE CASCADE,
    driver_id           uuid NOT NULL REFERENCES drivers(id) ON DELETE CASCADE,
    owner_id            uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    relationship_id     uuid NOT NULL REFERENCES owner_driver_relationships(id),
    status              varchar(20) NOT NULL DEFAULT 'ACTIVE', -- ACTIVE | ENDED
    from_date           date NOT NULL,
    to_date             date,
    version             bigint NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX ux_vehicle_driver_links_active_vehicle ON vehicle_driver_links(vehicle_id) WHERE status = 'ACTIVE';
CREATE UNIQUE INDEX ux_vehicle_driver_links_active_driver ON vehicle_driver_links(driver_id) WHERE status = 'ACTIVE';
);
CREATE INDEX ix_vdl_vehicle ON vehicle_driver_links(vehicle_id);
CREATE INDEX ix_vdl_driver ON vehicle_driver_links(driver_id);

-- V16__fleet_maintenance_logs.sql
CREATE TABLE maintenance_logs (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    vehicle_id          uuid NOT NULL REFERENCES vehicles(id),
    type                varchar(20) NOT NULL,
    date                date NOT NULL,
    odometer            integer,
    cost                numeric(12,2),
    next_due_date       date,
    notes               text,
    receipt_file_id     uuid REFERENCES files(id),
    version             integer NOT NULL DEFAULT 0,
    created_at          timestamptz NOT NULL DEFAULT now(),
    updated_at          timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_maint_vehicle ON maintenance_logs(vehicle_id);

-- V17__fleet_telematics_devices.sql
CREATE TABLE telematics_devices (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    vehicle_id          uuid NOT NULL REFERENCES vehicles(id),
    provider            varchar(50) NOT NULL,
    device_id           varchar(100) NOT NULL,
    active              boolean NOT NULL DEFAULT true,
    version             integer NOT NULL DEFAULT 0,
    created_at          timestamptz NOT NULL DEFAULT now(),
    updated_at          timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_telematics_provider_device ON telematics_devices(provider, device_id);
CREATE INDEX ix_telematics_vehicle ON telematics_devices(vehicle_id);

-- V18__fleet_bulk_jobs.sql
CREATE TABLE bulk_jobs (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    type                varchar(20) NOT NULL,  -- VEHICLES, DRIVERS
    file_id             uuid REFERENCES files(id),
    status              varchar(20) NOT NULL DEFAULT 'PROCESSING',
    total_rows          integer,
    success_rows        integer DEFAULT 0,
    failed_rows         integer DEFAULT 0,
    result_file_id      uuid REFERENCES files(id),
    version             integer NOT NULL DEFAULT 0,
    created_at          timestamptz NOT NULL DEFAULT now(),
    updated_at          timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_bulk_jobs_type ON bulk_jobs(type);
```

---

## 6. Events

### EVT-04: VehicleStatusChanged
```json
{
  "eventId": "uuid",
  "type": "VehicleStatusChanged",
  "occurredAt": "2026-12-07T10:30:00Z",
  "version": 1,
  "data": {
    "vehicleId": "uuid",
    "oldStatus": "AVAILABLE",
    "newStatus": "LISTED",
    "ownerId": "uuid"
  }
}
```
- Topic: `fleet-events`
- Producer: M04 (also M06, M10 via domain events)
- Consumers: M06 (listing gates), M11 (tracking), M13 (notifications)

---

## 7. Vehicle Status Machine

```mermaid
stateDiagram-v2
    [*] --> AVAILABLE : Vehicle created
    AVAILABLE --> LISTED : Listing published (M06)
    AVAILABLE --> UNDER_MAINTENANCE : Owner manual
    AVAILABLE --> INACTIVE : Owner manual
    LISTED --> ACTIVE : (synonym for LISTED)
    LISTED --> BOOKED : Request accepted (FTL, M08)
    LISTED --> AVAILABLE : Listing paused/expired (M06)
    BOOKED --> ON_TRIP : Trip started (M10)
    BOOKED --> LISTED : Request rejected/expired/cancelled
    ON_TRIP --> AVAILABLE_FOR_RETURN_LOAD : Trip delivered (M10)
    ON_TRIP --> AVAILABLE : Trip cancelled (admin)
    AVAILABLE_FOR_RETURN_LOAD --> LISTED : Return-load listing published (M09)
    AVAILABLE_FOR_RETURN_LOAD --> INACTIVE : Owner says "returning empty"
    UNDER_MAINTENANCE --> AVAILABLE : Owner manual
    INACTIVE --> AVAILABLE : Owner manual
```

---

## 8. Sequence Diagrams

### 8.1 Vehicle Creation & Listing Flow
```mermaid
sequenceDiagram
    actor O as Owner
    participant FE as Owner Portal
    participant API as FleetController
    participant VR as VehicleRepository
    participant KF as Kafka
    
    O->>FE: Add vehicle (reg, category, capacity)
    FE->>API: POST /vehicles
    API->>VR: Check reg_number unique
    VR-->>API: OK
    API->>VR: Save Vehicle (AVAILABLE)
    API->>KF: Publish VehicleStatusChanged (AVAILABLE)
    API-->>FE: {vehicleId, status: AVAILABLE}
    O->>FE: Create listing for vehicle
    FE->>M06: POST /listings {vehicleId, ...}
    M06->>VR: Update vehicle status=LISTED
    M06->>KF: Publish VehicleStatusChanged (LISTED)
```

### 8.2 Driver Invite Flow
```mermaid
sequenceDiagram
    actor O as Owner
    actor D as Driver
    participant FE as Owner Portal
    participant API as FleetController
    participant SMS as SMS Adapter
    participant DR as DriverRepository
    
    O->>FE: Invite driver (phone)
    FE->>API: POST /drivers {phone}
    API->>DR: Create Driver (verified=false)
    API->>SMS: Send invite with deep link
    SMS-->>D: SMS "Join TransTrack as driver for {owner}"
    D->>DriverApp: Install, register with same phone
    DriverApp->>M01: POST /auth/register {role: DRIVER}
    M01->>DR: Link user_id to Driver
    DriverApp->>M03: Upload DL, ID, Photo
    M03->>DR: Update driver verified=true
```

---

## 9. Error Codes

| Code | HTTP | When |
|------|------|------|
| ERR-FLT-DUPLICATE_VEHICLE | 409 | Vehicle number already registered |
| ERR-FLT-VEHICLE_IN_USE | 409 | Cannot deactivate a booked/on-trip vehicle |

---

## 10. Test Cases

| Test ID | Scenario | Expected |
|---------|----------|----------|
| TC-M04-01 | Create vehicle (valid) | 200 + vehicleId, status=AVAILABLE |
| TC-M04-02 | Create vehicle (duplicate reg) | 409 ERR-FLT-DUPLICATE_VEHICLE |
| TC-M04-03 | Edit vehicle (while LISTED) | Only photos editable |
| TC-M04-04 | Deactivate vehicle (BOOKED) | 409 ERR-FLT-VEHICLE_IN_USE |
| TC-M04-05 | Deactivate vehicle (AVAILABLE) | 200, status=INACTIVE, EVT-04 |
| TC-M04-06 | Invite driver (new phone) | Driver created, SMS sent |
| TC-M04-07 | Invite driver (existing user) | Driver linked, SMS sent |
| TC-M04-08 | Link driver to vehicle | 200, link created |
| TC-M04-09 | Link unverified driver | 422 ERR-KYC-NOT_VERIFIED |
| TC-M04-10 | Set UNDER_MAINTENANCE (from LISTED) | 200, listings paused |
| TC-M04-11 | Bulk upload vehicles | Job created, async processed |
| TC-M04-12 | Add maintenance log | 200 + logId |
| TC-M04-13 | Register telematics device | 200 + deviceId |

---

## 11. Traceability

| Requirement | API | Table | Event | Test |
|-------------|-----|-------|-------|------|
| FR-12 | API-FLT-01, 02 | T-vehicles | EVT-04 | TC-M04-01 to 05 |
| FR-13 | API-FLT-01, API-MST-01 | T-master_data | - | TC-M04-01 |
| FR-14 | API-FLT-03, 04 | T-drivers, T-vehicle_driver_links | - | TC-M04-06 to 09 |
| FR-15 | API-FLT-05 | T-vehicles | EVT-04 | TC-M04-05, 10 |
| FR-16 | API-FLT-07 | T-maintenance_logs | - | TC-M04-12 |
| FR-17 | API-TRK-08 | T-telematics_devices | - | TC-M04-13 |
| FR-100 | API-LST-08, API-TRP-03 | T-vehicles, T-listings | - | - |