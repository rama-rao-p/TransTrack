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

### 2.1 Vehicle Rules
1. Vehicle number is **unique across the platform** (fraud rule FR-165). Duplicate → admin review.
2. Category (FR-13) and body type from master data (M05). Capacity in kg and m³.
3. Vehicle status (FR-15): `AVAILABLE, LISTED, BOOKED, ON_TRIP, AVAILABLE_FOR_RETURN_LOAD, UNDER_MAINTENANCE, INACTIVE`
4. Status changes come **only from domain events** (listing published, request accepted, trip started/delivered), except manual Maintenance/Inactive.
5. Vehicle cannot be deactivated while `BOOKED` or `ON_TRIP`.

### 2.2 Driver Rules
1. **Driver invite**: owner enters driver's phone → SMS invite → driver logs in to Driver App and completes KYC.
2. Driver linked to vehicle via T-vehicle_driver_links.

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

### 4.1 API-FLT-01: List/Create Vehicles
```yaml
api_id: API-FLT-01
name: List / Add Vehicles
method: GET/POST
path: /api/v1/vehicles
roles: [OWNER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> (POST) }
request_body (POST):
  regNumber: string (required, unique)
  category: enum [TWO_WHEELER, MINI_TRUCK, PICKUP, LCV, HCV, TRAILER, CONTAINER]
  bodyType: enum [OPEN, CLOSED, CONTAINER, REFRIGERATED]
  capacityKg: integer (required, > 0)
  capacityM3: number (required, > 0)
  photos: array of fileId (optional)
validations:
  - regNumber unique across platform (ERR-FLT-DUPLICATE_VEHICLE)
  - category, bodyType valid master data
  - owner verified (M03 gate)
effects:
  - create Vehicle with status=AVAILABLE
  - if photos: link files
response_200: GET: { vehicles: [...] } / POST: { vehicleId, status: AVAILABLE, serverTime }
errors: [ERR-FLT-DUPLICATE_VEHICLE, ERR-VALIDATION, ERR-KYC-NOT_VERIFIED]
requirements: [FR-12]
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

### 4.3 API-FLT-03: List/Invite Drivers
```yaml
api_id: API-FLT-03
name: List / Invite Drivers
method: GET/POST
path: /api/v1/drivers
roles: [OWNER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> (POST) }
request_body (POST):
  phone: string (required, E.164)
  name: string (optional)
validations:
  - phone not already registered as driver for this owner
  - if phone exists as user → link, else send SMS invite
effects:
  - create Driver record (if new) with verified=false
  - send SMS invite with deep link to Driver App
response_200: GET: { drivers: [...] } / POST: { driverId, invited: boolean, serverTime }
errors: [ERR-VALIDATION]
requirements: [FR-14]
```

### 4.4 API-FLT-04: Link Driver to Vehicle
```yaml
api_id: API-FLT-04
name: Link Driver to Vehicle
method: PUT
path: /api/v1/vehicles/{vehicleId}/driver
roles: [OWNER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  driverId: uuid (required)
  from: date (required)
  to: date (optional)
validations:
  - vehicle belongs to caller
  - driver belongs to caller
  - driver verified (FR-11) or status=INVITED
effects:
  - create/update T-vehicle_driver_links
response_200: { linkId, vehicleId, driverId, from, to, serverTime }
errors: [ERR-ACCESS-NOT_OWNER, ERR-KYC-NOT_VERIFIED, ERR-VALIDATION]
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
-- V13__fleet_vehicles.sql
CREATE TABLE vehicles (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    owner_id            uuid NOT NULL REFERENCES users(id),
    reg_number          varchar(20) NOT NULL UNIQUE,
    category            varchar(20) NOT NULL,
    body_type           varchar(20) NOT NULL,
    capacity_kg         integer NOT NULL,
    capacity_m3         numeric(10,2) NOT NULL,
    status              varchar(30) NOT NULL DEFAULT 'AVAILABLE',
    verified            boolean NOT NULL DEFAULT false,
    home_base_point     geography(Point, 4326),
    version             integer NOT NULL DEFAULT 0,
    created_at          timestamptz NOT NULL DEFAULT now(),
    updated_at          timestamptz NOT NULL DEFAULT now(),
    created_by          uuid,
    updated_by          uuid
);
CREATE UNIQUE INDEX ux_vehicles_reg ON vehicles(reg_number);
CREATE INDEX ix_vehicles_owner ON vehicles(owner_id);
CREATE INDEX ix_vehicles_status ON vehicles(status);

-- V14__fleet_drivers.sql
CREATE TABLE drivers (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id             uuid REFERENCES users(id),  -- null if invited but not registered
    owner_id            uuid NOT NULL REFERENCES users(id),
    dl_class            varchar(10),
    verified            boolean NOT NULL DEFAULT false,
    emergency_contact   jsonb,
    version             integer NOT NULL DEFAULT 0,
    created_at          timestamptz NOT NULL DEFAULT now(),
    updated_at          timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_drivers_owner ON drivers(owner_id);
CREATE INDEX ix_drivers_user ON drivers(user_id);

-- V15__fleet_vehicle_driver_links.sql
CREATE TABLE vehicle_driver_links (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    vehicle_id          uuid NOT NULL REFERENCES vehicles(id),
    driver_id           uuid NOT NULL REFERENCES drivers(id),
    from_date           date NOT NULL,
    to_date             date,
    version             integer NOT NULL DEFAULT 0,
    created_at          timestamptz NOT NULL DEFAULT now(),
    updated_at          timestamptz NOT NULL DEFAULT now()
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