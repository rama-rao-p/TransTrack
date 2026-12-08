# LLD: M12 Incidents, SOS & Transshipment Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | M12 |
| Module Name | Incidents, SOS & Transshipment |
| Purpose | Handle problems during a trip: incident report, SOS, replacement vehicle, cost policy, help points |
| Requirements | FR-67, FR-178 – FR-185 |
| Web Screens | WS-OWN-12, WS-ADM-02, WS-ADM-07 |
| APIs | API-TRP-17, API-TRP-18, API-TRP-19, API-TRP-21 |
| Tables | T-incidents, T-transshipments, T-emergency_contacts |
| Events | EVT-22 IncidentReported, EVT-23 SosRaised, EVT-24 TransshipmentCompleted |
| Config | CFG-19 |

---

## 2. Business Rules

### 2.1 Incident Types (FR-178)
BREAKDOWN, ACCIDENT, PUNCTURE, POLICE_CHECK, ROAD_BLOCKED, THEFT, MEDICAL
Each has photos + GPS + note.

### 2.2 On Incident
- Trip → `ON_HOLD_INCIDENT`
- Notify customer/owner/admin with updated ETA (FR-179)

### 2.3 SOS (FR-67, FR-180)
- Highest priority → admin control-tower alarm + SMS to emergency contacts with live link

### 2.4 Transshipment (FR-181)
- When delay > CFG-19 (4h) or vehicle fails
- Owner/admin selects replacement vehicle (same owner or another accepted owner)
- New Trip leg; handover with OTP between drivers + photos (API-TRP-19)
- E-way bill vehicle updated (M17)

### 2.5 Cost Policy (FR-185)
- `VEHICLE_FAILURE → owner pays`
- `ACCIDENT → insurance/shared` (admin decides)
- Recorded in T-transshipments.cost_bearer

### 2.6 Help Points (FR-183, Phase 3)
- API-TRP-21 → Google Places (mechanics, tyre shops, hospitals, police)

### 2.7 Incident Log
- Every incident stored with timeline and resolution, linked to claims (FR-184)

---

## 3. Class Diagram

```
com.transtrack.core.incident/
├── api/
│   ├── IncidentController.java
│   ├── dto/
│   │   ├── IncidentReportRequest.java
│   │   ├── IncidentResponse.java
│   │   ├── SosRequest.java
│   │   ├── TransshipmentRequest.java
│   │   ├── TransshipmentHandoverRequest.java
│   │   ├── HelpPointsRequest.java
│   │   ├── ResolveIncidentRequest.java
│   │   └── HelpPointsResponse.java
│   └── OpenAPI annotations
├── application/
│   ├── ReportIncidentUseCase.java
│   ├── ReportSosUseCase.java
│   ├── InitiateTransshipmentUseCase.java
│   ├── HandoverTransshipmentUseCase.java
│   ├── GetHelpPointsUseCase.java
│   ├── ResolveIncidentUseCase.java
│   └── GetIncidentHistoryUseCase.java
├── domain/
│   ├── Incident.java (Entity)
│   ├── IncidentType.java (Enum: BREAKDOWN, ACCIDENT, PUNCTURE, POLICE_CHECK, ROAD_BLOCKED, THEFT, MEDICAL)
│   ├── IncidentStatus.java (Enum: OPEN, IN_PROGRESS, RESOLVED)
│   ├── Transshipment.java (Entity)
│   ├── TransshipmentStatus.java (Enum: INITIATED, HANDOVER_PENDING, COMPLETED)
│   ├── CostBearer.java (Enum: OWNER, INSURANCE, SHARED, PLATFORM)
│   ├── EmergencyContact.java (Entity)
│   ├── IncidentPolicy.java (Domain service)
│   └── TransshipmentPolicy.java
├── infrastructure/
│   ├── IncidentRepository.java (JPA)
│   ├── TransshipmentRepository.java (JPA)
│   ├── EmergencyContactRepository.java (JPA)
│   └── PlacesAdapter.java (Resilience4j)
├── events/
│   ├── IncidentReportedEvent.java
│   ├── SosRaisedEvent.java
│   └── TransshipmentCompletedEvent.java
├── jobs/
│   └── (none)
└── package-info.java (@ApplicationModule)
```

---

## 4. API Specifications

### 4.1 API-TRP-17: Report Incident
```yaml
api_id: API-TRP-17
name: Report Incident
method: POST
path: /api/v1/trips/{tripId}/incidents
roles: [DRIVER, OWNER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  type: enum [BREAKDOWN, ACCIDENT, PUNCTURE, POLICE_CHECK, ROAD_BLOCKED, THEFT, MEDICAL]
  note: string
  point: {lat, lng} (required)
  photos: array of fileId
validations:
  - trip accessible to caller
  - trip status allows incident (not DELIVERED/COMPLETED)
effects:
  - create Incident record
  - trip status=ON_HOLD_INCIDENT
  - publish EVT-22
  - notify customer/owner/admin with updated ETA (N-16)
response_200: { incidentId, tripStatus: ON_HOLD_INCIDENT, serverTime }
errors: [ERR-TRP-INVALID_STATE, ERR-ACCESS-NOT_OWNER]
requirements: [FR-178, FR-179]
```

### 4.2 API-TRP-18: SOS
```yaml
api_id: API-TRP-18
name: SOS / Emergency
method: POST
path: /api/v1/trips/{tripId}/sos
roles: [DRIVER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  point: {lat, lng} (required)
validations:
  - trip assigned to caller
effects:
  - create Incident with type=MEDICAL (or SOS)
  - trip status=ON_HOLD_INCIDENT
  - publish EVT-23 (highest priority)
  - control-tower alarm + SMS to emergency contacts with live tracking link
  - if offline: send SMS to platform SOS number with location
response_200: { incidentId, sosTriggered: true, serverTime }
errors: [ERR-ACCESS-NOT_OWNER]
requirements: [FR-67, FR-180]
```

### 4.3 API-TRP-19: Transshipment
```yaml
api_id: API-TRP-19
name: Transshipment (Replacement Vehicle + Handover)
method: POST
path: /api/v1/trips/{tripId}/transshipments  ·  /transshipments/{transshipmentId}/handover
roles: [OWNER, ADMIN_OPS, ADMIN_SUPER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body (initiate):
  reason: enum [VEHICLE_FAILURE, ACCIDENT, DELAY_EXCEEDED, OTHER]
  replacementVehicleId: uuid (required)
  replacementDriverId: uuid (required)
  costBearer: enum [OWNER, INSURANCE, SHARED, PLATFORM]
request_body (handover):
  outgoingDriverOtp: string (required)
  incomingDriverOtp: string (required)
  handoverPhotos: array of fileId (required)
  handoverPoint: {lat, lng} (required)
validations:
  - trip status=ON_HOLD_INCIDENT or delay > CFG-19
  - replacement vehicle/driver verified and available
  - handover: both OTPs match
effects:
  - initiate: create Transshipment, new Trip leg (leg_no+1), status=INITIATED
  - handover: update transshipment handover_at, status=COMPLETED, new trip status=EN_ROUTE_TO_PICKUP
  - update e-way bill vehicle (M17)
  - publish EVT-24
  - tracking continues seamlessly (history joins all legs)
response_200: { transshipmentId, newTripId, status, serverTime }
errors: [ERR-TRP-INVALID_STATE, ERR-ACCESS-NOT_OWNER, ERR-TRP-OTP_INVALID]
requirements: [FR-181, FR-182, FR-185]
```

### 4.4 API-TRP-21: Help Points
```yaml
api_id: API-TRP-21
name: Nearby Help Points
method: GET
path: /api/v1/help-points
roles: [DRIVER]
headers: { Authorization: Bearer <jwt> }
query_params:
  lat: number (required)
  lng: number (required)
  type: enum [MECHANIC, TYRE_SHOP, HOSPITAL, POLICE] (optional)
validations:
  - coordinates valid
effects:
  - call Places API (Google Places) for nearby places
  - return sorted by distance
response_200: { places: [{ name, type, address, phone, distanceKm, point }] }
errors: [ERR-VALIDATION, ERR-UPSTREAM-UNAVAILABLE]
requirements: [FR-183]
```

### 4.5 API-TRP-25: Resolve Incident
```yaml
api_id: API-TRP-25
name: Resolve Incident (Admin/Owner)
method: PUT
path: /api/v1/trips/{tripId}/incidents/{incidentId}
roles: [OWNER, ADMIN_OPS, ADMIN_SUPER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  resolution: string (required)
  costBearer: enum [OWNER, INSURANCE, SHARED, PLATFORM] (optional)
validations:
  - incident belongs to trip
  - incident status=OPEN
effects:
  - update incident status=RESOLVED, resolution, costBearer
  - if transshipment not needed: trip status=IN_TRANSIT (resume)
  - link to claims (M16)
response_200: { incidentId, status: RESOLVED, tripStatus, serverTime }
errors: [ERR-ACCESS-NOT_OWNER, ERR-VALIDATION]
requirements: [FR-184, FR-185]
```

---

## 5. Database Schema (DDL)

```sql
-- V47__incident_incidents.sql
CREATE TABLE incidents (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    trip_id             uuid NOT NULL REFERENCES trips(id),
    type                varchar(30) NOT NULL,
    note                text,
    point               geography(Point, 4326) NOT NULL,
    status              varchar(20) NOT NULL DEFAULT 'OPEN',  -- OPEN, IN_PROGRESS, RESOLVED
    resolution          text,
    cost_bearer         varchar(20),  -- OWNER, INSURANCE, SHARED, PLATFORM
    version             integer NOT NULL DEFAULT 0,
    created_at          timestamptz NOT NULL DEFAULT now(),
    updated_at          timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_incidents_trip ON incidents(trip_id);

-- V48__incident_transshipments.sql
CREATE TABLE transshipments (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    shipment_id             uuid NOT NULL REFERENCES shipments(id),
    from_trip_id            uuid NOT NULL REFERENCES trips(id),
    to_trip_id              uuid NOT NULL REFERENCES trips(id),
    reason                  varchar(30) NOT NULL,
    handover_at             timestamptz,
    cost_bearer             varchar(20) NOT NULL,  -- OWNER, INSURANCE, SHARED, PLATFORM
    extra_cost              numeric(12,2),
    status                  varchar(20) NOT NULL DEFAULT 'INITIATED',  -- INITIATED, HANDOVER_PENDING, COMPLETED
    version                 integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now(),
    updated_at              timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_transshipments_shipment ON transshipments(shipment_id);

-- V49__incident_emergency_contacts.sql
CREATE TABLE emergency_contacts (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id             uuid NOT NULL REFERENCES users(id),
    name                varchar(100) NOT NULL,
    phone               varchar(20) NOT NULL,
    version             integer NOT NULL DEFAULT 0,
    created_at          timestamptz NOT NULL DEFAULT now(),
    updated_at          timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_emergency_contacts_user ON emergency_contacts(user_id);
```

---

## 6. Events

### EVT-22: IncidentReported
```json
{
  "eventId": "uuid",
  "type": "IncidentReported",
  "occurredAt": "2026-12-07T10:30:00Z",
  "version": 1,
  "data": {
    "tripId": "uuid",
    "incidentId": "uuid",
    "type": "BREAKDOWN",
    "point": {"lat": 17.44, "lng": 78.35}
  }
}
```
- Topic: `trip-events`
- Producer: M12
- Consumers: M13 (N-16), M24 (control tower), M16 (claims)

### EVT-23: SosRaised
```json
{
  "eventId": "uuid",
  "type": "SosRaised",
  "occurredAt": "2026-12-07T10:30:00Z",
  "version": 1,
  "data": {
    "tripId": "uuid",
    "incidentId": "uuid",
    "point": {"lat": 17.44, "lng": 78.35}
  }
}
```
- Topic: `trip-events`
- Producer: M12
- Consumers: M13 (critical N-16), M24 (alarm)

### EVT-24: TransshipmentCompleted
```json
{
  "eventId": "uuid",
  "type": "TransshipmentCompleted",
  "occurredAt": "2026-12-07T10:30:00Z",
  "version": 1,
  "data": {
    "shipmentId": "uuid",
    "newTripId": "uuid",
    "fromTripId": "uuid",
    "toTripId": "uuid"
  }
}
```
- Topic: `trip-events`
- Producer: M12
- Consumers: M11 (tracking), M17 (e-way bill)

---

## 7. Configuration Parameters

| CFG Key | Default | Scope | Description |
|---------|---------|-------|-------------|
| CFG-19 | transshipment.delay-threshold | 4 h | Global | Delay threshold for transshipment |

---

## 8. Sequence Diagrams

### 8.1 Incident Reporting Flow
```mermaid
sequenceDiagram
    actor D as Driver
    participant API as IncidentController
    participant IR as IncidentRepository
    participant TR as TripRepository
    participant KF as Kafka
    participant N as NotificationService
    participant M24 as ControlTower
    
    D->>API: POST /trips/{id}/incidents {type: BREAKDOWN, point, photos}
    API->>IR: Save Incident
    API->>TR: UPDATE trip SET status=ON_HOLD_INCIDENT
    API->>KF: EVT-22 IncidentReported
    KF->>N: N-16 to Customer/Owner/Admin (updated ETA)
    KF->>M24: Alert on control tower
```

### 8.2 SOS Flow
```mermaid
sequenceDiagram
    actor D as Driver
    participant API as IncidentController
    participant IR as IncidentRepository
    participant EC as EmergencyContactRepository
    participant KF as Kafka
    participant N as NotificationService
    participant M24 as ControlTower
    
    D->>API: POST /trips/{id}/sos {point}
    API->>IR: Save Incident (type=SOS)
    API->>TR: UPDATE trip SET status=ON_HOLD_INCIDENT
    API->>EC: Get emergency contacts for driver
    API->>KF: EVT-23 SosRaised (high priority)
    KF->>N: SMS to emergency contacts + live link
    KF->>M24: ALARM + live location
    KF->>N: N-16 to Customer/Owner/Admin
```

### 8.3 Transshipment Flow
```mermaid
sequenceDiagram
    actor O as Owner/Admin
    participant API as IncidentController
    participant TR as TripRepository
    participant TS as TransshipmentRepository
    participant M10 as TripModule
    participant M17 as DocumentModule
    participant KF as Kafka
    
    O->>API: POST /trips/{id}/transshipments {replacementVehicleId, replacementDriverId, costBearer}
    API->>TR: Check delay > 4h or incident
    API->>TS: Create Transshipment
    API->>M10: Create new Trip leg (leg_no+1)
    API-->>O: {transshipmentId, newTripId}
    
    Note over O: At handover location
    O->>API: POST /transshipments/{id}/handover {outgoingOtp, incomingOtp, photos, point}
    API->>TS: Verify both OTPs
    API->>TS: Update status=COMPLETED, handover_at=now
    API->>TR: New trip status=EN_ROUTE_TO_PICKUP
    API->>M17: Update e-way bill vehicle
    API->>KF: EVT-24 TransshipmentCompleted
    KF->>M11: Tracking continues (history joins legs)
```

---

## 9. Test Cases

| Test ID | Scenario | Expected |
|---------|----------|----------|
| TC-M12-01 | Report incident (BREAKDOWN) | 200 + incidentId, trip=ON_HOLD_INCIDENT, EVT-22 |
| TC-M12-02 | Report incident (invalid trip status) | 409 ERR-TRP-INVALID_STATE |
| TC-M12-03 | SOS trigger | 200 + incidentId, EVT-23, control tower alarm, SMS to contacts |
| TC-M12-04 | SOS offline fallback | SMS sent to platform SOS number |
| TC-M12-05 | Initiate transshipment | 200 + transshipmentId, newTripId |
| TC-M12-06 | Transshipment handover (both OTPs match) | 200 + COMPLETED, new trip EN_ROUTE_TO_PICKUP |
| TC-M12-07 | Transshipment handover (OTP mismatch) | 400 ERR-TRP-OTP_INVALID |
| TC-M12-08 | Get help points | 200 + nearby places sorted by distance |
| TC-M12-09 | Resolve incident (resume trip) | 200 + RESOLVED, trip=IN_TRANSIT |
| TC-M12-10 | Resolve incident (cost bearer recorded) | cost_bearer stored, linked to claims |

---

## 10. Traceability

| Requirement | API | Table | Event | Test |
|-------------|-----|-------|-------|------|
| FR-67 | API-TRP-18 | T-incidents | EVT-23 | TC-M12-03, 04 |
| FR-178 | API-TRP-17 | T-incidents | EVT-22 | TC-M12-01, 02 |
| FR-179 | API-TRP-17 | T-trips | EVT-22 | TC-M12-01 |
| FR-180 | API-TRP-18 | T-incidents | EVT-23 | TC-M12-03 |
| FR-181 | API-TRP-19 | T-transshipments, T-trips | EVT-24 | TC-M12-05, 06 |
| FR-182 | - | T-location_pings | EVT-24 | - |
| FR-183 | API-TRP-21 | - | - | TC-M12-08 |
| FR-184 | API-TRP-25 | T-incidents | - | TC-M12-09 |
| FR-185 | API-TRP-19, 25 | T-transshipments.cost_bearer | - | TC-M12-10 |