# LLD: M10 Trip Execution Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | M10 |
| Module Name | Trip Execution (Shipment, Pickup, Delivery, POD) |
| Purpose | Run the trip from assignment to POD: driver assignment, pickup OTP, photos, waiting time, issues, delivery OTP, POD, partial/returned, ratings trigger |
| Requirements | FR-11, FR-33, FR-34, FR-36 – FR-42, FR-48 (timeline), FR-56 – FR-62, FR-83, FR-111, FR-128, FR-148, FR-169, FR-193 |
| Web Screens | WS-OWN-12, WS-CUS-08, WS-ADM-07 |
| APIs | API-TRP-01 … API-TRP-12, API-TRP-14, API-TRP-15, API-TRP-22, API-TRP-24, API-TRP-26 |
| Tables | T-shipments, T-shipment_stops, T-trips, T-trip_events, T-trip_photos, T-pods, T-trip_issues, T-share_links |
| Events | EVT-16 TripCreated, EVT-17 DriverAssigned, EVT-18 TripStatusChanged, EVT-19 PickupConfirmed, EVT-20 TripDelivered, EVT-21 TripIssueReported |
| Jobs | JOB-20 DriverAssignmentAckTimeoutJob, JOB-21 PickupNoShowJob |
| Config | CFG-04, CFG-06, CFG-08, CFG-23, CFG-29 |
| Errors | ERR-TRP-NOT_IN_GEOFENCE, ERR-TRP-OTP_INVALID, ERR-TRP-OTP_LOCKED, ERR-TRP-INVALID_STATE, ERR-TRP-DRIVER_NOT_VERIFIED |

---

## 2. Business Rules

### 2.1 Trip Status (FR-48)
```
CREATED → DRIVER_ASSIGNED → EN_ROUTE_TO_PICKUP → ARRIVED_AT_PICKUP → PICKED_UP → IN_TRANSIT → ARRIVED_AT_DROP → DELIVERED → COMPLETED
```
Exceptions: `CANCELLED, PICKUP_FAILED, DELIVERY_FAILED, RETURNED, ON_HOLD_INCIDENT, TRANSSHIPPED, DISPUTED, CLAIM_OPEN`

### 2.2 Shipment vs Trip
- **Shipment** = customer's booking (1)
- **Trip** = one vehicle leg (1..n, n > 1 after transshipment, FR-181)
- Return-load pickups create new Shipment + Trip (FR-128)

### 2.3 Key Rules
1. **Driver assignment** (FR-33, FR-100): owner picks verified driver. Driver acknowledges (FR-34, JOB-20).
2. **Driver info to customer** (FR-36): name, photo, masked number, vehicle number, rating.
3. **Start trip**: optional selfie check (FR-169, API-TRP-22) → `EN_ROUTE_TO_PICKUP` → Tracking starts (M11).
4. **Arrived at pickup** (FR-38): server checks latest ping within **200 m** (CFG-06) of pickup point, else ERR-TRP-NOT_IN_GEOFENCE. Starts waiting timer (FR-41). JOB-21 handles driver no-show (CP-8).
5. **Pickup OTP** (FR-39): 6-digit OTP (or QR = signed token) generated at trip creation, shown to customer. Max 3 wrong attempts → locked + admin alert.
6. **Pickup confirm** (FR-40, FR-188): ≥ 1 goods photo, item count, loading confirmation, optional weighbridge slip (weight compared ±10%; overload → block, FR-189) → `PICKED_UP` → EVT-19 → LR generated (M17).
7. **Waiting charges** (FR-41, CP-5): `max(0, waiting_minutes − free_minutes) × rate` added to bill.
8. **Issues** (FR-42, FR-62): types from master data; photos + note → EVT-21 → notify customer/owner/admin.
9. **Arrived at drop** (FR-56): geofence check. **Delivery OTP** (FR-57): sent to consignee by SMS/WhatsApp; visible on public tracking page.
10. **POD** (FR-58, FR-193): receiver name, signature image, ≥ 1 photo, timestamp, GPS, remarks (`OK / DAMAGED / SHORT / WET / TAMPERED`) → `DELIVERED` → EVT-20 → POD PDF, escrow claim-window timer (M14), return-load prompt (M09), rating requests (M23), share link expiry.
11. **Partial / returned** (FR-59): qty delivered < qty picked → `delivered_qty`, `returned_qty`, reason. Return leg can be created.
12. **Modify** (FR-26): allowed before `PICKED_UP`; repeat M08 re-acceptance rule.
13. **Admin manual assign / re-offer** (FR-83): WS-ADM-07 → API-TRP-26 (audited).

---

## 3. Class Diagram

```
com.transtrack.core.trip/
├── api/
│   ├── TripController.java
│   ├── dto/
│   │   ├── TripListRequest.java
│   │   ├── TripListResponse.java
│   │   ├── TripDetailResponse.java
│   │   ├── AssignDriverRequest.java
│   │   ├── DriverAckRequest.java
│   │   ├── StartTripRequest.java
│   │   ├── ArrivedPickupRequest.java
│   │   ├── VerifyPickupOtpRequest.java
│   │   ├── PickupConfirmRequest.java
│   │   ├── IssueReportRequest.java
│   │   ├── ArrivedDropRequest.java
│   │   ├── VerifyDeliveryOtpRequest.java
│   │   ├── PodRequest.java
│   │   ├── ReturnLoadAnswerRequest.java
│   │   ├── ShareLinkRequest.java
│   │   ├── HandoverCodeResponse.java
│   │   ├── TimelineResponse.java
│   │   ├── IncidentReportRequest.java
│   │   ├── SosRequest.java
│   │   ├── TransshipmentRequest.java
│   │   ├── SelfieCheckRequest.java
│   │   ├── ModifyTripRequest.java
│   │   ├── ResolveIncidentRequest.java
│   │   └── AdminAssignRequest.java
│   └── OpenAPI annotations
├── application/
│   ├── ListTripsUseCase.java
│   ├── GetTripUseCase.java
│   ├── AssignDriverUseCase.java
│   ├── DriverAcknowledgeUseCase.java
│   ├── StartTripUseCase.java
│   ├── ArrivedPickupUseCase.java
│   ├── VerifyPickupOtpUseCase.java
│   ├── ConfirmPickupUseCase.java
│   ├── ReportIssueUseCase.java
│   ├── ArrivedDropUseCase.java
│   ├── VerifyDeliveryOtpUseCase.java
│   ├── SubmitPodUseCase.java
│   ├── AnswerReturnLoadUseCase.java
│   ├── CreateShareLinkUseCase.java
│   ├── GetHandoverCodeUseCase.java
│   ├── GetTimelineUseCase.java
│   ├── ReportIncidentUseCase.java
│   ├── ReportSosUseCase.java
│   ├── TransshipmentUseCase.java
│   ├── SelfieCheckUseCase.java
│   ├── ModifyTripUseCase.java
│   ├── ResolveIncidentUseCase.java
│   └── AdminAssignUseCase.java
├── domain/
│   ├── Shipment.java (Entity)
│   ├── ShipmentStatus.java (Enum)
│   ├── Trip.java (Entity)
│   ├── TripStatus.java (Enum)
│   ├── TripEvent.java (Entity)
│   ├── TripPhoto.java (Entity)
│   ├── Pod.java (Entity)
│   ├── PodRemarks.java (Enum: OK, DAMAGED, SHORT, WET, TAMPERED)
│   ├── TripIssue.java (Entity)
│   ├── ShareLink.java (Entity)
│   ├── TripPolicy.java (Domain service)
│   ├── TripStateMachine.java
│   ├── GeofenceService.java
│   ├── OtpService.java (Trip OTPs)
│   └── WaitingChargeCalculator.java
├── infrastructure/
│   ├── ShipmentRepository.java (JPA)
│   ├── TripRepository.java (JPA)
│   ├── TripEventRepository.java (JPA)
│   ├── TripPhotoRepository.java (JPA)
│   ├── PodRepository.java (JPA)
│   ├── TripIssueRepository.java (JPA)
│   ├── ShareLinkRepository.java (JPA)
│   └── QuartzJobScheduler.java
├── events/
│   ├── TripCreatedEvent.java
│   ├── DriverAssignedEvent.java
│   ├── TripStatusChangedEvent.java
│   ├── PickupConfirmedEvent.java
│   ├── TripDeliveredEvent.java
│   └── TripIssueReportedEvent.java
├── jobs/
│   ├── DriverAssignmentAckTimeoutJob.java
│   └── PickupNoShowJob.java
└── package-info.java (@ApplicationModule)
```

---

## 4. API Specifications

### 4.1 API-TRP-01: List Trips
```yaml
api_id: API-TRP-01
name: List Trips
method: GET
path: /api/v1/trips
roles: [CUSTOMER, OWNER, DRIVER, BIZ_BOOKER, BIZ_ADMIN, ADMIN_OPS]
headers: { Authorization: Bearer <jwt> }
query_params:
  as: enum [customer, owner, driver] (required)
  status: string (optional, comma-separated)
  page: int
  size: int
validations:
  - as matches caller role
effects:
  - return paginated trips with shipment summary
response_200: { trips: [{ tripId, shipmentId, status, vehicle, driver, pickup, drop, dates, ... }], page, size, total }
errors: [ERR-ACCESS-NOT_OWNER]
requirements: [FR-86]
```

### 4.2 API-TRP-02: Trip Detail
```yaml
api_id: API-TRP-02
name: Trip Detail
method: GET
path: /api/v1/trips/{tripId}
roles: [CUSTOMER, OWNER, DRIVER, BIZ_BOOKER, BIZ_ADMIN, ADMIN_OPS]
headers: { Authorization: Bearer <jwt> }
validations:
  - caller has access to this trip (ownership or admin)
effects:
  - return full trip with timeline, driver card (masked), vehicle, shipment, documents
response_200: { tripId, shipmentId, status, legNo, vehicle, driver, timeline, documents, escrowStatus, ... }
errors: [ERR-ACCESS-NOT_OWNER]
requirements: [FR-36]
```

### 4.3 API-TRP-03: Assign/Reassign Driver
```yaml
api_id: API-TRP-03
name: Assign/Reassign Driver & Vehicle
method: PUT
path: /api/v1/trips/{tripId}/assignment
roles: [OWNER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  driverId: uuid (required)
  vehicleId: uuid (required)
validations:
  - trip belongs to caller's shipment
  - trip status IN (CREATED, DRIVER_ASSIGNED)
  - driver belongs to caller, verified
  - vehicle belongs to caller, status allows assignment
effects:
  - update trip.driverId, trip.vehicleId, status=DRIVER_ASSIGNED
  - publish EVT-17
  - schedule JOB-20 (CFG-04)
response_200: { tripId, status: DRIVER_ASSIGNED, serverTime }
errors: [ERR-TRP-INVALID_STATE, ERR-TRP-DRIVER_NOT_VERIFIED, ERR-ACCESS-NOT_OWNER, ERR-FLT-VEHICLE_IN_USE]
requirements: [FR-33, FR-100]
```

### 4.4 API-TRP-04: Driver Acknowledges Assignment
```yaml
api_id: API-TRP-04
name: Driver Accepts/Declines Assignment
method: POST
path: /api/v1/trips/{tripId}/driver-ack
roles: [DRIVER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  action: enum [ACCEPT, DECLINE]
  declineReason: string (if DECLINE)
validations:
  - trip assigned to caller
  - trip status = DRIVER_ASSIGNED
effects:
  - ACCEPT: cancel JOB-20, status stays DRIVER_ASSIGNED
  - DECLINE: cancel JOB-20, notify owner to reassign (N-31)
response_200: { tripId, action, serverTime }
errors: [ERR-TRP-INVALID_STATE, ERR-ACCESS-NOT_OWNER]
requirements: [FR-34]
```

### 4.5 API-TRP-05: Start Trip
```yaml
api_id: API-TRP-05
name: Start Trip (Tracking On)
method: POST
path: /api/v1/trips/{tripId}/start
roles: [DRIVER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  selfieFileId: uuid (optional, if selfie check enabled)
validations:
  - trip assigned to caller
  - trip status = DRIVER_ASSIGNED
  - if selfie required: verify face match (FR-169)
effects:
  - trip status=EN_ROUTE_TO_PICKUP, started_at=now
  - generate pickup OTP + delivery OTP (hash stored)
  - publish EVT-18
  - tracking service starts accepting pings
response_200: { tripId, status: EN_ROUTE_TO_PICKUP, pickupOtpHash, deliveryOtpHash, serverTime }
errors: [ERR-TRP-INVALID_STATE, ERR-TRP-DRIVER_NOT_VERIFIED, ERR-ACCESS-NOT_OWNER]
requirements: [FR-44]
```

### 4.6 API-TRP-06: Arrived at Pickup
```yaml
api_id: API-TRP-06
name: Arrived at Pickup
method: POST
path: /api/v1/trips/{tripId}/arrived-pickup
roles: [DRIVER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
validations:
  - trip assigned to caller
  - trip status = EN_ROUTE_TO_PICKUP
  - latest ping within CFG-06 (200m) of pickup point (ERR-TRP-NOT_IN_GEOFENCE)
effects:
  - trip status=ARRIVED_AT_PICKUP
  - start waiting timer
  - schedule JOB-21 (pickup time + 60 min)
  - publish EVT-18
response_200: { tripId, status: ARRIVED_AT_PICKUP, waitingStartedAt, serverTime }
errors: [ERR-TRP-NOT_IN_GEOFENCE, ERR-TRP-INVALID_STATE, ERR-ACCESS-NOT_OWNER]
requirements: [FR-38, FR-41]
```

### 4.7 API-TRP-07: Verify Pickup OTP
```yaml
api_id: API-TRP-07
name: Verify Pickup OTP / QR
method: POST
path: /api/v1/trips/{tripId}/pickup/verify-otp
roles: [DRIVER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  otp: string (6 digits, optional if QR)
  qrToken: string (optional, signed token)
validations:
  - trip assigned to caller
  - trip status = ARRIVED_AT_PICKUP
  - OTP/QR matches hash, attempts < 3 (ERR-TRP-OTP_LOCKED)
effects:
  - increment attempts on failure
  - success: trip status=PICKED_UP, picked_at=now, waiting_minutes calculated
  - cancel JOB-21
  - publish EVT-19
response_200: { tripId, status: PICKED_UP, waitingMinutes, waitingCharge, serverTime }
errors: [ERR-TRP-OTP_INVALID, ERR-TRP-OTP_LOCKED, ERR-TRP-INVALID_STATE, ERR-ACCESS-NOT_OWNER]
requirements: [FR-39]
```

### 4.8 API-TRP-08: Confirm Pickup
```yaml
api_id: API-TRP-08
name: Confirm Pickup (Photos, Count, Weighbridge)
method: POST
path: /api/v1/trips/{tripId}/pickup/confirm
roles: [DRIVER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  photos: array of fileId (required, ≥1)
  itemCount: integer (required)
  loadingConfirmed: boolean (required, must be true)
  weighbridgeSlipFileId: uuid (optional)
  weighbridgeWeightKg: number (optional)
validations:
  - trip status = PICKED_UP
  - photos ≥ 1, camera only (metadata check)
  - if weighbridge: weight compared with declared ±10% (FR-189)
  - overload check: weight > vehicle.capacity_kg → ERR-REQ-OVERLOAD
effects:
  - create TripPhotos (stage=PICKUP)
  - if weighbridge: store slip, compare weight
  - publish EVT-19 (if not already from OTP)
  - LR generated by M17
response_200: { tripId, status: PICKED_UP, weightCheck: {declared, actual, withinTolerance}, serverTime }
errors: [ERR-REQ-OVERLOAD, ERR-TRP-INVALID_STATE, ERR-ACCESS-NOT_OWNER]
requirements: [FR-40, FR-188, FR-189]
```

### 4.9 API-TRP-09: Report Issue
```yaml
api_id: API-TRP-09
name: Report Issue (Pickup/Delivery)
method: POST
path: /api/v1/trips/{tripId}/issues
roles: [DRIVER, OWNER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  stage: enum [PICKUP, DELIVERY]
  issueType: string (from master data: GOODS_NOT_READY, WRONG_ADDRESS, GOODS_MISMATCH, OVERWEIGHT, RECEIVER_NOT_AVAILABLE, ADDRESS_NOT_FOUND, DAMAGED_GOODS)
  note: string
  photos: array of fileId
validations:
  - trip accessible to caller
effects:
  - create TripIssue
  - publish EVT-21
  - notify customer/owner/admin
response_200: { issueId, serverTime }
errors: [ERR-ACCESS-NOT_OWNER]
requirements: [FR-42, FR-62]
```

### 4.10 API-TRP-10: Arrived at Drop
```yaml
api_id: API-TRP-10
name: Arrived at Drop
method: POST
path: /api/v1/trips/{tripId}/arrived-drop
roles: [DRIVER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
validations:
  - trip assigned to caller
  - trip status = IN_TRANSIT
  - latest ping within CFG-06 of drop point (ERR-TRP-NOT_IN_GEOFENCE)
effects:
  - trip status=ARRIVED_AT_DROP
  - publish EVT-18
response_200: { tripId, status: ARRIVED_AT_DROP, serverTime }
errors: [ERR-TRP-NOT_IN_GEOFENCE, ERR-TRP-INVALID_STATE, ERR-ACCESS-NOT_OWNER]
requirements: [FR-56]
```

### 4.11 API-TRP-11: Verify Delivery OTP
```yaml
api_id: API-TRP-11
name: Verify Delivery OTP
method: POST
path: /api/v1/trips/{tripId}/delivery/verify-otp
roles: [DRIVER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  otp: string (6 digits)
validations:
  - trip assigned to caller
  - trip status = ARRIVED_AT_DROP
  - OTP matches hash, attempts < 3 (ERR-TRP-OTP_LOCKED)
effects:
  - increment attempts on failure
  - success: allows POD submission
response_200: { tripId, otpVerified: true, serverTime }
errors: [ERR-TRP-OTP_INVALID, ERR-TRP-OTP_LOCKED, ERR-TRP-INVALID_STATE, ERR-ACCESS-NOT_OWNER]
requirements: [FR-57]
```

### 4.12 API-TRP-12: Submit POD
```yaml
api_id: API-TRP-12
name: Submit Proof of Delivery
method: POST
path: /api/v1/trips/{tripId}/pod
roles: [DRIVER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  receiverName: string (required)
  signatureFileId: uuid (required)
  photos: array of fileId (required, ≥1)
  remarks: enum [OK, DAMAGED, SHORT, WET, TAMPERED] (required)
  remarksPhotos: array of fileId (if not OK)
  deliveredQtyKg: number (required)
  returnedQtyKg: number (default 0)
  returnReason: string (if returned > 0)
validations:
  - trip status = ARRIVED_AT_DROP
  - delivery OTP verified
  - deliveredQtyKg ≤ pickedUpQtyKg
effects:
  - create Pod record
  - trip status=DELIVERED, delivered_at=now
  - if returnedQty > 0: create return shipment leg
  - publish EVT-20
  - POD PDF generated (M17)
  - escrow claim window starts (M14)
  - return-load prompt (M09)
  - rating requests (M23)
  - share links expire (CFG-25)
response_200: { tripId, status: DELIVERED, podId, serverTime }
errors: [ERR-TRP-INVALID_STATE, ERR-ACCESS-NOT_OWNER, ERR-TRP-OTP_LOCKED]
requirements: [FR-58, FR-59, FR-193]
```

### 4.13 API-TRP-14: Create Share Link
```yaml
api_id: API-TRP-14
name: Create Public Tracking Link
method: POST
path: /api/v1/trips/{tripId}/share-links
roles: [CUSTOMER, OWNER, DRIVER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
validations:
  - trip accessible to caller
effects:
  - generate 128-bit random token
  - create ShareLink with expires_at = delivered_at + CFG-25 (2h grace)
response_200: { token, shareUrl, expiresAt, serverTime }
errors: [ERR-ACCESS-NOT_OWNER]
requirements: [FR-47]
```

### 4.14 API-TRP-15: Get Handover Code (Pickup OTP/QR)
```yaml
api_id: API-TRP-15
name: Get Pickup OTP/QR for Customer
method: GET
path: /api/v1/trips/{tripId}/handover-code
roles: [CUSTOMER, OWNER]
headers: { Authorization: Bearer <jwt> }
validations:
  - trip accessible to caller
  - trip status IN (ARRIVED_AT_PICKUP, PICKED_UP)
effects:
  - return pickup OTP (plain) and QR (signed token with public key)
response_200: { otp, qrToken, expiresAt, serverTime }
errors: [ERR-ACCESS-NOT_OWNER, ERR-TRP-INVALID_STATE]
requirements: [FR-39]
```

### 4.15 API-TRP-16: Trip Timeline
```yaml
api_id: API-TRP-16
name: Get Trip Timeline
method: GET
path: /api/v1/trips/{tripId}/timeline
roles: [CUSTOMER, OWNER, DRIVER, BIZ_BOOKER, BIZ_ADMIN, ADMIN_OPS]
headers: { Authorization: Bearer <jwt> }
validations:
  - trip accessible to caller
effects:
  - return TripEvents ordered by time
response_200: { events: [{ status, at, point, actor, note }] }
errors: [ERR-ACCESS-NOT_OWNER]
requirements: [FR-48]
```

### 4.16 API-TRP-22: Driver Selfie Check
```yaml
api_id: API-TRP-22
name: Driver Selfie Face Match
method: POST
path: /api/v1/trips/{tripId}/selfie-check
roles: [DRIVER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  selfieFileId: uuid (required)
validations:
  - trip assigned to caller
  - trip status = DRIVER_ASSIGNED
  - face match score ≥ threshold (adapter)
effects:
  - if match: allow trip start
  - if fail: admin alert (FR-169)
response_200: { match: boolean, score, serverTime }
errors: [ERR-UPSTREAM-UNAVAILABLE, ERR-TRP-INVALID_STATE]
requirements: [FR-169]
```

### 4.17 API-TRP-24: Modify Trip Before Pickup
```yaml
api_id: API-TRP-24
name: Modify Trip Before Pickup
method: PATCH
path: /api/v1/trips/{tripId}
roles: [CUSTOMER, OWNER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  pickupPoint: {lat, lng} (optional)
  dropPoints: array (optional)
  preferredPickupAt: timestamptz (optional)
  consigneeName: string (optional)
  consigneePhone: string (optional)
validations:
  - trip accessible to caller
  - trip status IN (CREATED, DRIVER_ASSIGNED, EN_ROUTE_TO_PICKUP, ARRIVED_AT_PICKUP)
  - if price/route changes: owner must re-accept (M08)
effects:
  - update trip/shipment
  - if owner re-accept needed: status back to REQUESTED
response_200: { tripId, modifiedFields, reAcceptRequired: boolean, serverTime }
errors: [ERR-TRP-INVALID_STATE, ERR-ACCESS-NOT_OWNER]
requirements: [FR-26]
```

### 4.18 API-TRP-26: Admin Manual Assign / Re-offer
```yaml
api_id: API-TRP-26
name: Admin Manual Assign / Re-offer
method: POST
path: /api/v1/admin/trips/{tripId}/assign
roles: [ADMIN_OPS, ADMIN_SUPER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  ownerId: uuid (required)
  vehicleId: uuid (required)
  driverId: uuid (required)
  action: enum [ASSIGN, RE_OFFER]
validations:
  - admin role
  - target owner/vehicle/driver valid and verified
effects:
  - ASSIGN: directly assign, publish EVT-17, notify owner
  - RE_OFFER: find matching listings, notify owners (N-01)
  - audit log
response_200: { tripId, action, serverTime }
errors: [ERR-AUTH-ROLE_NOT_ALLOWED, ERR-VALIDATION]
requirements: [FR-35, FR-83]
```

---

## 5. Database Schema (DDL)

```sql
-- V34__trip_shipments.sql
CREATE TABLE shipments (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    request_id              uuid NOT NULL REFERENCES booking_requests(id),
    customer_id             uuid NOT NULL REFERENCES users(id),
    owner_id                uuid NOT NULL REFERENCES users(id),
    status                  varchar(20) NOT NULL,
    fare_breakdown_json     jsonb,
    consignee_name          varchar(100),
    consignee_phone         varchar(20),
    goods_json              jsonb,
    version                 integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now(),
    updated_at              timestamptz NOT NULL DEFAULT now(),
    created_by              uuid,
    updated_by              uuid
);
CREATE INDEX ix_shipments_request ON shipments(request_id);
CREATE INDEX ix_shipments_customer ON shipments(customer_id);
CREATE INDEX ix_shipments_owner ON shipments(owner_id);

-- V35__trip_trips.sql
CREATE TABLE trips (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    shipment_id             uuid NOT NULL REFERENCES shipments(id),
    leg_no                  integer NOT NULL DEFAULT 1,
    vehicle_id              uuid REFERENCES vehicles(id),
    driver_id               uuid REFERENCES drivers(id),
    status                  varchar(30) NOT NULL DEFAULT 'CREATED',
    pickup_otp_hash         varchar(64),
    delivery_otp_hash       varchar(64),
    otp_attempts            integer NOT NULL DEFAULT 0,
    planned_route_polyline  geometry(LineString, 4326),
    started_at              timestamptz,
    picked_at               timestamptz,
    delivered_at            timestamptz,
    waiting_minutes         integer,
    version                 integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now(),
    updated_at              timestamptz NOT NULL DEFAULT now(),
    created_by              uuid,
    updated_by              uuid
);
CREATE INDEX ix_trips_shipment ON trips(shipment_id);
CREATE INDEX ix_trips_driver_status ON trips(driver_id, status);
CREATE INDEX ix_trips_vehicle_status ON trips(vehicle_id, status);
CREATE UNIQUE INDEX ux_trips_shipment_leg ON trips(shipment_id, leg_no);

-- V36__trip_trip_events.sql
CREATE TABLE trip_events (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    trip_id             uuid NOT NULL REFERENCES trips(id),
    status              varchar(30) NOT NULL,
    at                  timestamptz NOT NULL DEFAULT now(),
    point               geography(Point, 4326),
    actor_id            uuid REFERENCES users(id),
    note                text,
    version             integer NOT NULL DEFAULT 0
);
CREATE INDEX ix_trip_events_trip ON trip_events(trip_id, at);

-- V37__trip_trip_photos.sql
CREATE TABLE trip_photos (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    trip_id             uuid NOT NULL REFERENCES trips(id),
    stage               varchar(20) NOT NULL,  -- PICKUP, DROP, INCIDENT, HANDOVER
    file_id             uuid NOT NULL REFERENCES files(id),
    taken_at            timestamptz NOT NULL,
    point               geography(Point, 4326),
    version             integer NOT NULL DEFAULT 0
);
CREATE INDEX ix_trip_photos_trip ON trip_photos(trip_id);

-- V38__trip_pods.sql
CREATE TABLE pods (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    trip_id                 uuid NOT NULL REFERENCES trips(id),
    receiver_name           varchar(100) NOT NULL,
    signature_file_id       uuid NOT NULL REFERENCES files(id),
    remarks                 varchar(20) NOT NULL,  -- OK, DAMAGED, SHORT, WET, TAMPERED
    delivered_qty_kg        numeric(12,2) NOT NULL,
    returned_qty_kg         numeric(12,2) NOT NULL DEFAULT 0,
    return_reason           text,
    point                   geography(Point, 4326) NOT NULL,
    at                      timestamptz NOT NULL DEFAULT now(),
    version                 integer NOT NULL DEFAULT 0
);
CREATE INDEX ix_pods_trip ON pods(trip_id);

-- V39__trip_trip_issues.sql
CREATE TABLE trip_issues (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    trip_id             uuid NOT NULL REFERENCES trips(id),
    stage               varchar(20) NOT NULL,
    issue_type          varchar(50) NOT NULL,
    note                text,
    files               uuid[],
    status              varchar(20) NOT NULL DEFAULT 'OPEN',
    version             integer NOT NULL DEFAULT 0,
    created_at          timestamptz NOT NULL DEFAULT now(),
    updated_at          timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_trip_issues_trip ON trip_issues(trip_id);

-- V40__trip_share_links.sql
CREATE TABLE share_links (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    trip_id             uuid NOT NULL REFERENCES trips(id),
    token               varchar(64) NOT NULL UNIQUE,
    created_by          uuid NOT NULL REFERENCES users(id),
    expires_at          timestamptz,
    revoked             boolean NOT NULL DEFAULT false,
    version             integer NOT NULL DEFAULT 0,
    created_at          timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_share_links_token ON share_links(token);
CREATE INDEX ix_share_links_trip ON share_links(trip_id);
```

---

## 6. Events

### EVT-16: TripCreated
```json
{
  "eventId": "uuid",
  "type": "TripCreated",
  "occurredAt": "2026-12-07T10:30:00Z",
  "version": 1,
  "data": { "tripId": "uuid", "shipmentId": "uuid" }
}
```
- Topic: `trip-events`
- Producer: M10 (on accept)
- Consumers: M11 (tracking), M17 (documents)

### EVT-17: DriverAssigned
```json
{
  "eventId": "uuid",
  "type": "DriverAssigned",
  "occurredAt": "2026-12-07T10:30:00Z",
  "version": 1,
  "data": { "tripId": "uuid", "driverId": "uuid" }
}
```
- Topic: `trip-events`
- Producer: M10
- Consumers: M13 (N-07)

### EVT-18: TripStatusChanged
```json
{
  "eventId": "uuid",
  "type": "TripStatusChanged",
  "occurredAt": "2026-12-07T10:30:00Z",
  "version": 1,
  "data": { "tripId": "uuid", "status": "PICKED_UP" }
}
```
- Topic: `trip-events`
- Producer: M10
- Consumers: M11 (tracking), M13 (N-08), M24 (control tower)

### EVT-19: PickupConfirmed
```json
{
  "eventId": "uuid",
  "type": "PickupConfirmed",
  "occurredAt": "2026-12-07T10:30:00Z",
  "version": 1,
  "data": { "tripId": "uuid", "waitingMinutes": 45, "waitingCharge": 500 }
}
```
- Topic: `trip-events`
- Producer: M10
- Consumers: M17 (LR), M14 (payment), M13 (N-08)

### EVT-20: TripDelivered
```json
{
  "eventId": "uuid",
  "type": "TripDelivered",
  "occurredAt": "2026-12-07T10:30:00Z",
  "version": 1,
  "data": { "tripId": "uuid", "deliveredAt": "2026-12-07T10:30:00Z" }
}
```
- Topic: `trip-events`
- Producer: M10
- Consumers: M09 (return load), M14 (escrow), M17 (POD/invoice), M23 (ratings), M11 (tracking), M13 (N-17)

### EVT-21: TripIssueReported
```json
{
  "eventId": "uuid",
  "type": "TripIssueReported",
  "occurredAt": "2026-12-07T10:30:00Z",
  "version": 1,
  "data": { "tripId": "uuid", "issueType": "GOODS_MISMATCH" }
}
```
- Topic: `trip-events`
- Producer: M10
- Consumers: M13 (notifications), M24

---

## 7. Jobs

### JOB-20: DriverAssignmentAckTimeoutJob
- **Trigger**: One-shot at assignment + CFG-04 (60s)
- **Action**: If driver hasn't acknowledged → notify owner to reassign (N-31)

### JOB-21: PickupNoShowJob
- **Trigger**: One-shot at pickup time + 60 min
- **Action**: If trip still ARRIVED_AT_PICKUP → driver no-show → apply CP-8, re-offer (FR-149)

---

## 8. Trip State Machine

```mermaid
stateDiagram-v2
    [*] --> CREATED : Request accepted
    CREATED --> DRIVER_ASSIGNED : Owner assigns driver
    DRIVER_ASSIGNED --> EN_ROUTE_TO_PICKUP : Driver starts trip (API-TRP-05)
    EN_ROUTE_TO_PICKUP --> ARRIVED_AT_PICKUP : Driver arrives (API-TRP-06)
    ARRIVED_AT_PICKUP --> PICKED_UP : OTP verified + pickup confirmed
    PICKED_UP --> IN_TRANSIT : Auto
    IN_TRANSIT --> ARRIVED_AT_DROP : Driver arrives at drop
    ARRIVED_AT_DROP --> DELIVERED : Delivery OTP + POD
    DELIVERED --> COMPLETED : Auto (after claim window)
    
    CREATED --> CANCELLED : Admin cancel
    DRIVER_ASSIGNED --> CANCELLED : Admin cancel
    EN_ROUTE_TO_PICKUP --> PICKUP_FAILED : JOB-21 (no-show)
    ARRIVED_AT_PICKUP --> PICKUP_FAILED : JOB-21
    ARRIVED_AT_DROP --> DELIVERY_FAILED : Max OTP attempts
    DELIVERED --> RETURNED : Partial/returned goods
    IN_TRANSIT --> ON_HOLD_INCIDENT : Incident reported
    ON_HOLD_INCIDENT --> IN_TRANSIT : Incident resolved
    IN_TRANSIT --> TRANSSHIPPED : Transshipment
    DELIVERED --> DISPUTED : Dispute raised
    DELIVERED --> CLAIM_OPEN : Claim raised
```

---

## 9. Configuration Parameters

| CFG Key | Default | Scope | Description |
|---------|---------|-------|-------------|
| CFG-04 | driver.assignment-ack-timeout | 60 s | Global | Driver ack timeout |
| CFG-06 | geofence.radius | 200 m | City | Geofence radius |
| CFG-08 | waiting.free-minutes / rate | 60 min / ₹/hr | City+Vehicle | Waiting charges |
| CFG-23 | otp.* | 3 attempts | Global | Trip OTP attempts |
| CFG-29 | media.limits | 300KB, 10/stage | Global | Media limits |

---

## 10. Error Codes

| Code | HTTP | When |
|------|------|------|
| ERR-TRP-NOT_IN_GEOFENCE | 422 | Driver not within geofence radius |
| ERR-TRP-OTP_INVALID | 400 | Wrong trip OTP |
| ERR-TRP-OTP_LOCKED | 423 | Locked after 3 attempts |
| ERR-TRP-INVALID_STATE | 409 | Trip action out of order |
| ERR-TRP-DRIVER_NOT_VERIFIED | 422 | Assigning unverified driver |

---

## 11. Sequence Diagrams

### 11.1 Pickup Flow
```mermaid
sequenceDiagram
    actor D as Driver
    actor C as Customer
    participant API as TripController
    participant TR as TripRepository
    participant KF as Kafka
    participant M11 as TrackingService
    participant M17 as DocumentModule
    
    D->>API: POST /trips/{id}/arrived-pickup
    API->>TR: Check geofence (latest ping from M11)
    TR-->>API: Within 200m
    API->>TR: status=ARRIVED_AT_PICKUP
    API->>KF: EVT-18
    API-->>D: {waitingStartedAt}
    
    C->>API: GET /trips/{id}/handover-code
    API-->>C: {otp, qrToken}
    
    D->>API: POST /trips/{id}/pickup/verify-otp {otp}
    API->>TR: Verify OTP hash
    TR-->>API: Match
    API->>TR: status=PICKED_UP, picked_at=now
    API->>KF: EVT-19
    
    D->>API: POST /trips/{id}/pickup/confirm {photos, count, weighbridge}
    API->>M17: Generate LR (async)
    API-->>D: {weightCheck}
```

### 11.2 Delivery & POD Flow
```mermaid
sequenceDiagram
    actor D as Driver
    actor C as Consignee
    participant API as TripController
    participant TR as TripRepository
    participant KF as Kafka
    participant M17 as DocumentModule
    participant M14 as PaymentModule
    participant M09 as ReturnLoadModule
    participant M23 as RatingModule
    
    D->>API: POST /trips/{id}/arrived-drop
    API->>TR: Check geofence
    API->>TR: status=ARRIVED_AT_DROP
    API->>KF: EVT-18
    
    C->>C: Receives delivery OTP (N-13)
    D->>API: POST /trips/{id}/delivery/verify-otp {otp}
    API->>TR: Verify OTP
    
    D->>API: POST /trips/{id}/pod {receiver, signature, photos, remarks, deliveredQty}
    API->>TR: Create POD, status=DELIVERED
    API->>KF: EVT-20
    
    KF->>M17: Generate POD PDF + Invoice
    KF->>M14: Start claim window (CFG-12)
    KF->>M09: Return-load prompt
    KF->>M23: Rating requests (N-29)
```

---

## 12. Test Cases

| Test ID | Scenario | Expected |
|---------|----------|----------|
| TC-M10-01 | List trips (as owner) | 200 + paginated trips |
| TC-M10-02 | Get trip detail | 200 + full detail with timeline |
| TC-M10-03 | Assign driver (valid) | 200 + DRIVER_ASSIGNED, EVT-17 |
| TC-M10-04 | Assign unverified driver | 422 ERR-TRP-DRIVER_NOT_VERIFIED |
| TC-M10-05 | Driver accepts assignment | 200 + ACCEPT, JOB-20 cancelled |
| TC-M10-06 | Driver declines assignment | 200 + DECLINE, owner notified |
| TC-M10-07 | Driver ack timeout (JOB-20) | Owner notified to reassign |
| TC-M10-08 | Start trip (selfie check) | 200 + EN_ROUTE_TO_PICKUP, OTPs generated |
| TC-M10-09 | Arrived at pickup (geofence OK) | 200 + ARRIVED_AT_PICKUP, waiting timer |
| TC-M10-10 | Arrived at pickup (geofence fail) | 422 ERR-TRP-NOT_IN_GEOFENCE |
| TC-M10-11 | Verify pickup OTP (valid) | 200 + PICKED_UP, EVT-19 |
| TC-M10-12 | Verify pickup OTP (3 wrong) | 423 ERR-TRP-OTP_LOCKED, admin alert |
| TC-M10-13 | Confirm pickup (with weighbridge) | 200 + weightCheck, LR generated |
| TC-M10-14 | Confirm pickup (overload) | 422 ERR-REQ-OVERLOAD |
| TC-M10-15 | Report pickup issue | 200 + issueId, EVT-21 |
| TC-M10-16 | Arrived at drop (geofence OK) | 200 + ARRIVED_AT_DROP |
| TC-M10-17 | Verify delivery OTP (valid) | 200 + otpVerified |
| TC-M10-18 | Submit POD (OK) | 200 + DELIVERED, EVT-20, POD PDF |
| TC-M10-19 | Submit POD (DAMAGED + photos) | 200 + DELIVERED, claim window starts |
| TC-M10-20 | Submit POD (partial + return) | 200 + DELIVERED, return shipment created |
| TC-M10-21 | Create share link | 200 + token, shareUrl |
| TC-M10-22 | Get handover code (pickup OTP) | 200 + otp, qrToken |
| TC-M10-23 | Get timeline | 200 + ordered events |
| TC-M10-24 | Selfie check (match) | 200 + match=true |
| TC-M10-25 | Selfie check (fail) | 200 + match=false, admin alert |
| TC-M10-26 | Modify before pickup | 200 + modified, reAcceptRequired |
| TC-M10-27 | Admin manual assign | 200 + assigned, audited |
| TC-M10-28 | Pickup no-show (JOB-21) | CP-8 applied, re-offer triggered |

---

## 13. Traceability

| Requirement | API | Table | Event | Job | Test |
|-------------|-----|-------|-------|-----|------|
| FR-11 | API-TRP-03 | T-trips | - | - | TC-M10-04 |
| FR-33 | API-TRP-03 | T-trips | EVT-17 | - | TC-M10-03 |
| FR-34 | API-TRP-04 | T-trips | - | JOB-20 | TC-M10-05, 06, 07 |
| FR-36 | API-TRP-02 | T-trips | - | - | TC-M10-02 |
| FR-37 | API-TRP-05 | - | - | - | - |
| FR-38 | API-TRP-06 | T-trips | EVT-18 | - | TC-M10-09, 10 |
| FR-39 | API-TRP-07, 15 | T-trips | EVT-19 | - | TC-M10-11, 12 |
| FR-40 | API-TRP-08 | T-trip_photos | EVT-19 | - | TC-M10-13, 14 |
| FR-41 | API-TRP-06 | T-trips.waiting_minutes | - | JOB-21 | TC-M10-09 |
| FR-42 | API-TRP-09 | T-trip_issues | EVT-21 | - | TC-M10-15 |
| FR-48 | API-TRP-16 | T-trip_events | - | - | TC-M10-23 |
| FR-56 | API-TRP-10 | T-trips | EVT-18 | - | TC-M10-16 |
| FR-57 | API-TRP-11 | T-trips | - | - | TC-M10-17 |
| FR-58 | API-TRP-12 | T-pods | EVT-20 | - | TC-M10-18, 19 |
| FR-59 | API-TRP-12 | T-pods | EVT-20 | - | TC-M10-20 |
| FR-60 | API-PAY-06 | - | - | - | - |
| FR-61 | - | T-pods | EVT-20 | - | - |
| FR-62 | API-TRP-09 | T-trip_issues | EVT-21 | - | - |
| FR-83 | API-TRP-26 | T-trips | - | - | TC-M10-27 |
| FR-111 | - | T-shipments, T-trips | EVT-11 | - | - |
| FR-128 | - | T-shipments, T-trips | EVT-11 | - | - |
| FR-148 | API-TRP-06 | T-trips | - | JOB-21 | TC-M10-28 |
| FR-169 | API-TRP-22 | - | - | - | TC-M10-24, 25 |
| FR-193 | API-TRP-12 | T-pods.remarks | EVT-20 | - | TC-M10-19 |