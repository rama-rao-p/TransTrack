# LLD: M08 Booking Request & Owner Response Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | M08 |
| Module Name | Booking Request & Owner Response |
| Purpose | Customers send requests on listings; owners respond; 30-min hold; expiry; capacity lock; counter-offers; booking quote |
| Requirements | FR-18 – FR-27, FR-32 – FR-35, FR-108 – FR-111, FR-121, FR-124 – FR-127, FR-132 (trigger), FR-133 (trigger), FR-135 – FR-142, FR-170 (declaration), FR-209 (approval gate) |
| Web Screens | WS-CUS-04, WS-CUS-06, WS-OWN-08, WS-BIZ-02, WS-ADM-07 |
| APIs | API-REQ-01 … API-REQ-09 |
| Tables | T-booking_requests, T-request_events, T-counter_offers, T-shipment_stops, T-approvals |
| Events | EVT-09 RequestCreated, EVT-10 RequestOnHold, EVT-11 RequestAccepted, EVT-12 RequestRejected, EVT-13 RequestExpired, EVT-14 RequestCancelled, EVT-15 RequestAutoDeclined |
| Jobs | JOB-01 HoldReminderJob, JOB-02 HoldExpiryJob, JOB-03 ResponseWindowExpiryJob, JOB-22 RecurringBookingJob, JOB-27 CounterOfferExpiryJob |
| Config | CFG-01, CFG-02, CFG-03 |
| Errors | ERR-REQ-NOT_FIT_MATERIAL, ERR-REQ-NOT_FIT_CAPACITY, ERR-REQ-NOT_FIT_DATE, ERR-REQ-INVALID_STATE, ERR-REQ-HOLD_USED, ERR-REQ-OVERLOAD, ERR-REQ-RESTRICTED_GOODS |

---

## 2. Business Rules

### 2.1 Request Fields (T-booking_requests)
`id, listing_id, customer_id, company_id, request_type {BOOKING, RETURN_PICKUP}, booking_mode {INSTANT, SCHEDULED, RECURRING}, pickup_point, pickup_address, drop_point(s) (T-shipment_stops for multi-stop FR-20), material_code, qty_kg, qty_m3, packages, goods_desc, goods_value, special_handling {FRAGILE, PERISHABLE, HAZARDOUS}, photos[], consignee_name, consignee_phone, preferred_pickup_at, offered_price, quoted_price_breakdown_json, insurance_opt_in, restricted_goods_declared, status, hold_used, hold_started_at, hold_expires_at, response_deadline, decided_at, reject_reason_code, version`

### 2.2 State Machine
```
PENDING_APPROVAL → REQUESTED
REQUESTED → ACCEPTED / REJECTED / ON_HOLD / CANCELLED / EXPIRED / AUTO_DECLINED
ON_HOLD → ACCEPTED / REJECTED / CANCELLED / EXPIRED / AUTO_DECLINED
```
Never auto-accept from ON_HOLD or REQUESTED.

### 2.3 Business Rules
1. **Pre-check** (API-REQ-09): returns suggested vehicle type, estimated distance/time, price breakdown with taxes, typical route price
2. **Fit check** (FR-109): material in listing's materials; qty ≤ remaining; pickup time in window; weight ≤ vehicle capacity; restricted goods declared "not restricted"
3. **Business approval** (FR-209): if amount > limit → `PENDING_APPROVAL`, approver notified (N-22). Once approved → `REQUESTED`
4. On `REQUESTED`: set `response_deadline = now + CFG-01`, schedule JOB-03, publish EVT-09 → N-01 to owner (push with actions)
5. **Accept & Concurrency Race-Condition Guards** (API-REQ-04): inside `@Transactional` + JPA `@Version`, acquire `SELECT ... FOR UPDATE` locks on `booking_requests`, `listings`, and `vehicles`; **recheck status before every critical mutation** (`request` still `REQUESTED`/`ON_HOLD`, `listing` still `ACTIVE`, `vehicle.is_verified == TRUE` with non-expired docs, linked Driver still `APPROVED` and not `SUSPENDED`/`EXPIRED`); for **FTL**, set `remaining_kg = 0`, transition `listing` -> `BOOKED` (**hidden from Customer search**) and `vehicle` -> `BOOKED` (blocking `UNAVAILABLE` toggle), and auto-decline competing requests; for **PTL**, decrement `remaining_*` (keeping `ACTIVE` until 0, or if Owner later pauses availability, moving `listing` -> `PAUSED` to stop new bookings while allowing existing accepted shipments to finish); cancel Quartz jobs; create Shipment + Trip (M10); create escrow PENDING (M14); publish EVT-11
6. **Reject** (API-REQ-05): optional reason → EVT-12 → N-04 to customer with alternatives
7. **Will Be Back Soon** (API-REQ-06): only from REQUESTED, only if `hold_used = false`; set ON_HOLD, `hold_expires_at = now + CFG-02`, schedule JOB-01 (+15, +25), JOB-02 (+30), cancel JOB-03 → EVT-10 → N-03 to customer with countdown
8. **Expiry** (JOB-02/JOB-03): move to EXPIRED only if still REQUESTED/ON_HOLD (never auto-accept) → EVT-13 → N-05 + alternatives
9. **Cancel by customer** (API-REQ-07): allowed in REQUESTED/ON_HOLD/PENDING_APPROVAL at no charge (CP-1)
10. **Counter-offer** (FR-96, Phase 2): max 3 rounds, each valid 30 min (JOB-27)
11. **Driver assignment ack** (FR-34): after acceptance, driver must acknowledge within CFG-04 (JOB-20). If decline/timeout → owner notified to reassign
12. **Re-offer** (FR-35, FR-149): if owner cancels after accepting, or driver no-show (CP-8) → suggest other matching listings to customer, alert admin
13. **Recurring bookings** (FR-23, Phase 3): JOB-22 creates new request per schedule
14. **Modify before pickup** (FR-26): pickup time/drop/consignee can change → owner must re-accept if price/route changes

---

## 3. Class Diagram

```
com.transtrack.core.request/
├── api/
│   ├── BookingRequestController.java
│   ├── dto/
│   │   ├── BookingRequestRequest.java
│   │   ├── BookingRequestResponse.java
│   │   ├── RequestQuoteRequest.java
│   │   ├── RequestQuoteResponse.java
│   │   ├── AcceptRequest.java
│   │   ├── RejectRequest.java
│   │   ├── HoldRequest.java
│   │   ├── CancelRequest.java
│   │   ├── CounterOfferRequest.java
│   │   └── RequestDetailResponse.java
│   └── OpenAPI annotations
├── application/
│   ├── CreateRequestUseCase.java
│   ├── GetRequestUseCase.java
│   ├── GetRequestsUseCase.java
│   ├── AcceptRequestUseCase.java
│   ├── RejectRequestUseCase.java
│   ├── HoldRequestUseCase.java
│   ├── CancelRequestUseCase.java
│   ├── CounterOfferUseCase.java
│   ├── PreCheckRequestUseCase.java
│   └── ModifyRequestUseCase.java
├── domain/
│   ├── BookingRequest.java (Entity)
│   ├── RequestType.java (Enum: BOOKING, RETURN_PICKUP)
│   ├── BookingMode.java (Enum: INSTANT, SCHEDULED, RECURRING)
│   ├── RequestStatus.java (Enum: PENDING_APPROVAL, REQUESTED, ON_HOLD, ACCEPTED, REJECTED, CANCELLED, EXPIRED, AUTO_DECLINED)
│   ├── RequestEvent.java (Entity)
│   ├── CounterOffer.java (Entity)
│   ├── ShipmentStop.java (Entity)
│   ├── Approval.java (Entity)
│   ├── RejectReason.java (Enum: PRICE_TOO_LOW, ROUTE_NOT_PREFERRED, MATERIAL_NOT_SUITABLE, VEHICLE_OR_DRIVER_NOT_AVAILABLE, OTHER)
│   ├── RequestPolicy.java (Domain service)
│   ├── RequestStateMachine.java
│   ├── FitCheckService.java
│   └── CapacityLockService.java
├── infrastructure/
│   ├── BookingRequestRepository.java (JPA)
│   ├── RequestEventRepository.java (JPA)
│   ├── CounterOfferRepository.java (JPA)
│   ├── ShipmentStopRepository.java (JPA)
│   ├── ApprovalRepository.java (JPA)
│   └── QuartzJobScheduler.java
├── events/
│   ├── RequestCreatedEvent.java
│   ├── RequestOnHoldEvent.java
│   ├── RequestAcceptedEvent.java
│   ├── RequestRejectedEvent.java
│   ├── RequestExpiredEvent.java
│   ├── RequestCancelledEvent.java
│   └── RequestAutoDeclinedEvent.java
├── jobs/
│   ├── HoldReminderJob.java
│   ├── HoldExpiryJob.java
│   ├── ResponseWindowExpiryJob.java
│   ├── RecurringBookingJob.java
│   └── CounterOfferExpiryJob.java
└── package-info.java (@ApplicationModule)
```

---

## 4. API Specifications

### 4.1 API-REQ-01: Send Booking/Pickup Request
```yaml
api_id: API-REQ-01
name: Send Booking Request
method: POST
path: /api/v1/listings/{listingId}/requests
roles: [CUSTOMER, BIZ_BOOKER, BIZ_ADMIN]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  requestType: enum [BOOKING, RETURN_PICKUP] (default BOOKING)
  bookingMode: enum [INSTANT, SCHEDULED, RECURRING] (default INSTANT)
  pickupPoint: {lat, lng} (required)
  pickupAddress: string (required)
  dropPoints: array of {seq, point, address, contactName, contactPhone, type} (required, min 1)
  materialCode: string (required)
  qtyKg: number (required)
  qtyM3: number (optional)
  packages: integer (optional)
  goodsDesc: string (optional)
  goodsValue: number (optional)
  specialHandling: array of enum [FRAGILE, PERISHABLE, HAZARDOUS]
  photos: array of fileId
  consigneeName: string (required)
  consigneePhone: string (required)
  preferredPickupAt: timestamptz (required)
  offeredPrice: number (optional)
  insuranceOptIn: boolean (default false)
  restrictedGoodsDeclared: boolean (required, must be true)
  recurringPattern: object (if RECURRING)
validations:
  - listing exists, status ACTIVE
  - fit check: material in listing.materials, qty ≤ remaining, preferredPickupAt in [availableFrom, availableUntil], weight ≤ vehicle capacity
  - restrictedGoodsDeclared = true (ERR-REQ-RESTRICTED_GOODS)
  - if business customer: check approval rules (FR-209)
effects:
  - create BookingRequest
  - if approval needed: status=PENDING_APPROVAL, create Approval, publish EVT-39
  - else: status=REQUESTED, response_deadline=now+CFG-01, schedule JOB-03, publish EVT-09
response_200: { requestId, status, responseDeadline, serverTime }
errors: [ERR-REQ-NOT_FIT_MATERIAL, ERR-REQ-NOT_FIT_CAPACITY, ERR-REQ-NOT_FIT_DATE, ERR-REQ-OVERLOAD, ERR-REQ-RESTRICTED_GOODS, ERR-VALIDATION]
requirements: [FR-108, FR-121]
```

### 4.2 API-REQ-02: Get Request Detail
```yaml
api_id: API-REQ-02
name: Get Request Detail
method: GET
path: /api/v1/requests/{requestId}
roles: [CUSTOMER, OWNER, BIZ_BOOKER, BIZ_ADMIN, ADMIN_OPS]
headers: { Authorization: Bearer <jwt> }
validations:
  - caller is customer, owner, or admin
effects:
  - return request with countdown fields (holdExpiresAt, responseDeadline, serverTime)
response_200: { requestId, ..., holdExpiresAt, responseDeadline, serverTime, holdUsed }
errors: [ERR-ACCESS-NOT_OWNER]
requirements: [FR-125, FR-138]
```

### 4.3 API-REQ-03: List Requests
```yaml
api_id: API-REQ-03
name: List Requests (Inbox / My Requests)
method: GET
path: /api/v1/requests
roles: [CUSTOMER, OWNER, BIZ_BOOKER, BIZ_ADMIN, ADMIN_OPS]
headers: { Authorization: Bearer <jwt> }
query_params:
  as: enum [owner, customer] (required)
  status: string (optional, comma-separated)
  page: int
  size: int
validations:
  - as=owner → caller must be listing owner
  - as=customer → caller must be request customer
effects:
  - return paginated requests with listing summary, customer/owner info, countdown fields
response_200: { requests: [...], page, size, total }
errors: [ERR-ACCESS-NOT_OWNER]
requirements: [FR-110]
```

### 4.4 API-REQ-04: Accept Request
```yaml
api_id: API-REQ-04
name: Accept Request
method: POST
path: /api/v1/requests/{requestId}/accept
roles: [OWNER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  driverId: uuid (optional)
  vehicleId: uuid (optional)
validations:
  - request belongs to caller's listing
  - request status IN (REQUESTED, ON_HOLD)
  - if provided: driver/vehicle belong to caller, driver verified
  - FTL: listing remaining capacity ≥ request qty
  - PTL: listing remaining capacity ≥ request qty
effects:
  - lock request and listing rows (SELECT FOR UPDATE)
  - request status=ACCEPTED, decided_at=now
  - cancel JOB-01, JOB-02, JOB-03 for this request
  - FTL: listing.remaining_*=0, status=BOOKED, auto-decline other REQUESTED/ON_HOLD requests on same listing (EVT-15)
  - PTL: reduce listing.remaining_* by request qty
  - create Shipment + Trip (M10) in one transaction
  - create Escrow PENDING (M14)
  - publish EVT-11 RequestAccepted
response_200: { requestId, status: ACCEPTED, shipmentId, tripId, serverTime }
errors: [ERR-REQ-INVALID_STATE, ERR-ACCESS-NOT_OWNER, ERR-KYC-NOT_VERIFIED, ERR-FLT-VEHICLE_IN_USE]
requirements: [FR-110, FR-124, FR-135]
```

### 4.5 API-REQ-05: Reject Request
```yaml
api_id: API-REQ-05
name: Reject Request
method: POST
path: /api/v1/requests/{requestId}/reject
roles: [OWNER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  reason: enum [PRICE_TOO_LOW, ROUTE_NOT_PREFERRED, MATERIAL_NOT_SUITABLE, VEHICLE_OR_DRIVER_NOT_AVAILABLE, OTHER] (optional)
  reasonText: string (if OTHER)
validations:
  - request belongs to caller's listing
  - request status IN (REQUESTED, ON_HOLD)
effects:
  - request status=REJECTED, decided_at=now, reject_reason_code=reason
  - cancel Quartz jobs
  - publish EVT-12
response_200: { requestId, status: REJECTED, serverTime }
errors: [ERR-REQ-INVALID_STATE, ERR-ACCESS-NOT_OWNER]
requirements: [FR-135, FR-142]
```

### 4.6 API-REQ-06: Will Be Back Soon (Hold)
```yaml
api_id: API-REQ-06
name: Will Be Back Soon (Hold)
method: POST
path: /api/v1/requests/{requestId}/hold
roles: [OWNER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body: {}
validations:
  - request belongs to caller's listing
  - request status = REQUESTED
  - request.hold_used = false (ERR-REQ-HOLD_USED)
effects:
  - request status=ON_HOLD, hold_used=true, hold_started_at=now, hold_expires_at=now+CFG-02
  - schedule JOB-01 at +15min and +25min, JOB-02 at +30min
  - cancel JOB-03
  - publish EVT-10
response_200: { requestId, status: ON_HOLD, holdExpiresAt, serverTime }
errors: [ERR-REQ-INVALID_STATE, ERR-REQ-HOLD_USED, ERR-ACCESS-NOT_OWNER]
requirements: [FR-136, FR-137]
```

### 4.7 API-REQ-07: Cancel Request (Customer)
```yaml
api_id: API-REQ-07
name: Cancel Request
method: POST
path: /api/v1/requests/{requestId}/cancel
roles: [CUSTOMER, BIZ_BOOKER, BIZ_ADMIN]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  reason: string (required, from CANCEL_REASON master data)
validations:
  - request belongs to caller (or company)
  - request status IN (REQUESTED, ON_HOLD, PENDING_APPROVAL)
effects:
  - request status=CANCELLED
  - cancel Quartz jobs
  - publish EVT-14
  - if was ON_HOLD: listing stays ACTIVE
  - cancellation policy CP-1 (no charge)
response_200: { requestId, status: CANCELLED, serverTime }
errors: [ERR-REQ-INVALID_STATE, ERR-ACCESS-NOT_OWNER]
requirements: [FR-138, CP-1]
```

### 4.8 API-REQ-08: Counter-Offers
```yaml
api_id: API-REQ-08
name: Counter-Offer
method: POST
path: /api/v1/requests/{requestId}/counter-offers  ·  /counter-offers/{counterOfferId}/respond
roles: [CUSTOMER, OWNER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body (create):
  price: number (required)
  validForMinutes: integer (default 30, max 30)
request_body (respond):
  action: enum [ACCEPT, REJECT]
validations:
  - request status IN (REQUESTED, ON_HOLD)
  - max 3 rounds per request
  - price > 0
effects:
  - create CounterOffer with expires_at=now+validForMinutes
  - schedule JOB-27
  - on respond ACCEPT: update request.offered_price, continue normal flow
  - on respond REJECT or expiry: counter_offer status=REJECTED/EXPIRED
response_200: { counterOfferId, status, expiresAt, serverTime }
errors: [ERR-REQ-INVALID_STATE, ERR-VALIDATION]
requirements: [FR-96]
```

### 4.9 API-REQ-09: Pre-Check / Quote
```yaml
api_id: API-REQ-09
name: Pre-Check Fit + Price Quote
method: POST
path: /api/v1/requests/quote
roles: [CUSTOMER, BIZ_BOOKER, BIZ_ADMIN]
headers: { Authorization: Bearer <jwt> }
request_body:
  listingId: uuid
  pickupPoint: {lat, lng}
  dropPoint: {lat, lng}
  materialCode: string
  qtyKg: number
  qtyM3: number
  preferredPickupAt: timestamptz
validations:
  - listing exists, ACTIVE
  - fit check (same as API-REQ-01 but no restricted goods check)
effects:
  - return suggested vehicle type, estimated distance/time (Maps), price breakdown with taxes, typical route price
response_200: { vehicleSuggestion, distanceKm, estimatedTimeMin, priceBreakdown: {base, perKm, perKg, waiting, toll, loading, tax, total}, typicalPrice, serverTime }
errors: [ERR-REQ-NOT_FIT_MATERIAL, ERR-REQ-NOT_FIT_CAPACITY, ERR-REQ-NOT_FIT_DATE, ERR-REQ-OVERLOAD]
requirements: [FR-21, FR-22, FR-31, FR-109]
```

---

## 5. Database Schema (DDL)

```sql
-- V28__request_booking_requests.sql
CREATE TABLE booking_requests (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    listing_id              uuid NOT NULL REFERENCES listings(id),
    customer_id             uuid NOT NULL REFERENCES users(id),
    company_id              uuid REFERENCES companies(id),
    request_type            varchar(20) NOT NULL DEFAULT 'BOOKING',  -- BOOKING, RETURN_PICKUP
    booking_mode            varchar(20) NOT NULL DEFAULT 'INSTANT',  -- INSTANT, SCHEDULED, RECURRING
    pickup_point            geography(Point, 4326) NOT NULL,
    pickup_address          text NOT NULL,
    material_code           varchar(50) NOT NULL REFERENCES master_data(code),
    qty_kg                  numeric(12,2) NOT NULL,
    qty_m3                  numeric(10,2),
    packages                integer,
    goods_desc              text,
    goods_value             numeric(14,2),
    special_handling        varchar(20)[],
    photos                  uuid[],
    consignee_name          varchar(100) NOT NULL,
    consignee_phone         varchar(20) NOT NULL,
    preferred_pickup_at     timestamptz NOT NULL,
    offered_price           numeric(14,2),
    quoted_price_breakdown  jsonb,
    insurance_opt_in        boolean NOT NULL DEFAULT false,
    restricted_goods_declared boolean NOT NULL DEFAULT false,
    status                  varchar(20) NOT NULL DEFAULT 'REQUESTED',
    hold_used               boolean NOT NULL DEFAULT false,
    hold_started_at         timestamptz,
    hold_expires_at         timestamptz,
    response_deadline       timestamptz NOT NULL,
    decided_at              timestamptz,
    reject_reason_code      varchar(30),
    recurring_pattern       jsonb,
    version                 integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now(),
    updated_at              timestamptz NOT NULL DEFAULT now(),
    created_by              uuid,
    updated_by              uuid
);
CREATE INDEX ix_req_listing_status ON booking_requests(listing_id, status);
CREATE INDEX ix_req_customer ON booking_requests(customer_id);
CREATE INDEX ix_req_hold_expiry ON booking_requests(hold_expires_at) WHERE status = 'ON_HOLD';
CREATE INDEX ix_req_response_deadline ON booking_requests(response_deadline) WHERE status IN ('REQUESTED', 'PENDING_APPROVAL');

-- V29__request_request_events.sql
CREATE TABLE request_events (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    request_id          uuid NOT NULL REFERENCES booking_requests(id),
    from_status         varchar(20),
    to_status           varchar(20) NOT NULL,
    actor_id            uuid NOT NULL REFERENCES users(id),
    reason              text,
    at                  timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_req_events_request ON request_events(request_id);

-- V30__request_counter_offers.sql
CREATE TABLE counter_offers (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    request_id          uuid NOT NULL REFERENCES booking_requests(id),
    by_party            varchar(10) NOT NULL,  -- OWNER, CUSTOMER
    price               numeric(14,2) NOT NULL,
    round               integer NOT NULL DEFAULT 1,
    expires_at          timestamptz NOT NULL,
    status              varchar(20) NOT NULL DEFAULT 'PENDING',  -- PENDING, ACCEPTED, REJECTED, EXPIRED
    version             integer NOT NULL DEFAULT 0,
    created_at          timestamptz NOT NULL DEFAULT now(),
    updated_at          timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_counter_offers_request ON counter_offers(request_id);

-- V31__request_shipment_stops.sql
CREATE TABLE shipment_stops (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    request_id          uuid REFERENCES booking_requests(id),
    shipment_id         uuid REFERENCES shipments(id),
    seq                 integer NOT NULL,
    type                varchar(10) NOT NULL,  -- PICKUP, DROP
    point               geography(Point, 4326) NOT NULL,
    address             text NOT NULL,
    contact_name        varchar(100),
    contact_phone       varchar(20),
    version             integer NOT NULL DEFAULT 0,
    created_at          timestamptz NOT NULL DEFAULT now(),
    updated_at          timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_stops_request ON shipment_stops(request_id);
CREATE INDEX ix_stops_shipment ON shipment_stops(shipment_id);

-- V32__request_approvals.sql
CREATE TABLE approvals (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    request_id          uuid NOT NULL REFERENCES booking_requests(id),
    company_id          uuid NOT NULL REFERENCES companies(id),
    approver_id         uuid REFERENCES users(id),
    status              varchar(20) NOT NULL DEFAULT 'PENDING',  -- PENDING, APPROVED, REJECTED
    decided_at          timestamptz,
    version             integer NOT NULL DEFAULT 0,
    created_at          timestamptz NOT NULL DEFAULT now(),
    updated_at          timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_approvals_request ON approvals(request_id);
CREATE INDEX ix_approvals_company ON approvals(company_id);
```

---

## 6. Events

### EVT-09: RequestCreated
```json
{
  "eventId": "uuid",
  "type": "RequestCreated",
  "occurredAt": "2026-12-07T10:30:00Z",
  "version": 1,
  "data": {
    "requestId": "uuid",
    "listingId": "uuid",
    "ownerId": "uuid",
    "customerId": "uuid",
    "deadline": "2026-12-07T11:00:00Z"
  }
}
```
- Topic: `request-events`
- Producer: M08
- Consumers: M13 (N-01), M19 (reliability)

### EVT-10: RequestOnHold
```json
{
  "eventId": "uuid",
  "type": "RequestOnHold",
  "occurredAt": "2026-12-07T10:30:00Z",
  "version": 1,
  "data": {
    "requestId": "uuid",
    "holdExpiresAt": "2026-12-07T11:00:00Z"
  }
}
```
- Topic: `request-events`
- Producer: M08
- Consumers: M13 (N-03)

### EVT-11: RequestAccepted
```json
{
  "eventId": "uuid",
  "type": "RequestAccepted",
  "occurredAt": "2026-12-07T10:30:00Z",
  "version": 1,
  "data": {
    "requestId": "uuid",
    "shipmentId": "uuid",
    "tripId": "uuid",
    "listingId": "uuid",
    "ownerId": "uuid",
    "customerId": "uuid"
  }
}
```
- Topic: `request-events`
- Producer: M08
- Consumers: M10 (trip creation), M14 (escrow), M13 (N-02), M19, M18 (price history)

### EVT-12: RequestRejected
```json
{
  "eventId": "uuid",
  "type": "RequestRejected",
  "occurredAt": "2026-12-07T10:30:00Z",
  "version": 1,
  "data": {
    "requestId": "uuid",
    "reason": "PRICE_TOO_LOW"
  }
}
```
- Topic: `request-events`
- Producer: M08
- Consumers: M13 (N-04), M19

### EVT-13: RequestExpired
```json
{
  "eventId": "uuid",
  "type": "RequestExpired",
  "occurredAt": "2026-12-07T11:00:00Z",
  "version": 1,
  "data": {
    "requestId": "uuid",
    "wasOnHold": true
  }
}
```
- Topic: `request-events`
- Producer: M08 (JOB-02/JOB-03)
- Consumers: M13 (N-05), M19

### EVT-14: RequestCancelled
```json
{
  "eventId": "uuid",
  "type": "RequestCancelled",
  "occurredAt": "2026-12-07T10:30:00Z",
  "version": 1,
  "data": {
    "requestId": "uuid"
  }
}
```
- Topic: `request-events`
- Producer: M08
- Consumers: M13

### EVT-15: RequestAutoDeclined
```json
{
  "eventId": "uuid",
  "type": "RequestAutoDeclined",
  "occurredAt": "2026-12-07T10:30:00Z",
  "version": 1,
  "data": {
    "requestId": "uuid"
  }
}
```
- Topic: `request-events`
- Producer: M08 (on FTL accept)
- Consumers: M13 (N-04)

---

## 7. Jobs

### JOB-01: HoldReminderJob
- **Trigger**: One-shot at hold +15 min and +25 min
- **Action**: If request still ON_HOLD → notify owner (N-09)

### JOB-02: HoldExpiryJob
- **Trigger**: One-shot at hold +30 min (CFG-02)
- **Action**: If request still ON_HOLD → status=EXPIRED, publish EVT-13

### JOB-03: ResponseWindowExpiryJob
- **Trigger**: One-shot at response_deadline (CFG-01)
- **Action**: If request still REQUESTED → status=EXPIRED, publish EVT-13

### JOB-22: RecurringBookingJob
- **Trigger**: Cron per recurrence rule
- **Action**: Create new BookingRequest per schedule (Phase 3)

### JOB-27: CounterOfferExpiryJob
- **Trigger**: One-shot at counter_offer.expires_at
- **Action**: If counter_offer still PENDING → status=EXPIRED

---

## 8. Configuration Parameters

| CFG Key | Default | Scope | Description |
|---------|---------|-------|-------------|
| CFG-01 | request.response-window | 30 min | Global/City | Response deadline |
| CFG-02 | request.hold-duration | 30 min | Global | Hold duration |
| CFG-03 | request.hold-reminders | +15, +25 min | Global | Reminder offsets |

---

## 9. Error Codes

| Code | HTTP | When |
|------|------|------|
| ERR-REQ-NOT_FIT_MATERIAL | 422 | Material not in listing's materials |
| ERR-REQ-NOT_FIT_CAPACITY | 422 | Quantity exceeds remaining capacity |
| ERR-REQ-NOT_FIT_DATE | 422 | Pickup time outside availability window |
| ERR-REQ-OVERLOAD | 422 | Weight above vehicle capacity |
| ERR-REQ-RESTRICTED_GOODS | 422 | Restricted goods declaration missing |
| ERR-REQ-INVALID_STATE | 409 | Action not allowed in current status |
| ERR-REQ-HOLD_USED | 409 | "Will Be Back Soon" already used |

---

## 10. Sequence Diagrams

### 10.1 Request Creation with Business Approval
```mermaid
sequenceDiagram
    actor C as Customer
    participant API as RequestController
    participant RR as RequestRepository
    participant KF as Kafka
    participant N as NotificationService
    participant A as Approver
    
    C->>API: POST /listings/{id}/requests {amount: 50000}
    API->>RR: Fit check + approval check
    alt amount > limit
        API->>RR: Create request (PENDING_APPROVAL)
        API->>RR: Create Approval record
        API->>KF: EVT-39 BookingApprovalRequired
        KF->>N: N-22 to Approver (Approve/Reject)
        A->>API: POST /approvals/{id}/decision {action: APPROVE}
        API->>RR: Update request=REQUESTED, response_deadline=now+CFG-01
        API->>KF: EVT-09 RequestCreated
        KF->>N: N-01 to Owner
    else no approval needed
        API->>RR: Create request (REQUESTED)
        API->>KF: EVT-09
        KF->>N: N-01 to Owner
    end
```

### 10.2 Owner Accept Flow (with FTL Auto-Decline)
```mermaid
sequenceDiagram
    actor O as Owner
    participant API as RequestController
    participant RR as RequestRepository
    participant LR as ListingRepository
    participant KF as Kafka
    participant N as NotificationService
    
    O->>API: POST /requests/{id}/accept {driverId}
    API->>RR: SELECT * FROM requests WHERE id=? FOR UPDATE
    API->>LR: SELECT * FROM listings WHERE id=? FOR UPDATE
    RR-->>API: Request (REQUESTED)
    LR-->>API: Listing (FTL, remaining=full)
    API->>RR: UPDATE request SET status=ACCEPTED
    API->>LR: UPDATE listing SET remaining_kg=0, status=BOOKED
    API->>RR: UPDATE other_requests SET status=AUTO_DECLINED WHERE listing_id=? AND status IN ('REQUESTED','ON_HOLD')
    API->>KF: EVT-11 RequestAccepted
    API->>KF: EVT-15 RequestAutoDeclined (for each declined)
    KF->>N: N-02 to Customer
    KF->>N: N-04 to Auto-declined customers
    KF->>M10: Create Shipment+Trip
    KF->>M14: Create Escrow
```

---

## 11. Test Cases

| Test ID | Scenario | Expected |
|---------|----------|----------|
| TC-M08-01 | Create request (fit) | 200 + requestId, REQUESTED |
| TC-M08-02 | Create request (material mismatch) | 422 ERR-REQ-NOT_FIT_MATERIAL |
| TC-M08-03 | Create request (capacity exceeded) | 422 ERR-REQ-NOT_FIT_CAPACITY |
| TC-M08-04 | Create request (date outside window) | 422 ERR-REQ-NOT_FIT_DATE |
| TC-M08-05 | Create request (overload) | 422 ERR-REQ-OVERLOAD |
| TC-M08-06 | Create request (restricted goods not declared) | 422 ERR-REQ-RESTRICTED_GOODS |
| TC-M08-07 | Create request (business approval needed) | 200 + requestId, PENDING_APPROVAL |
| TC-M08-08 | Approve business request | Request → REQUESTED, EVT-09 |
| TC-M08-09 | Owner accept (REQUESTED) | 200 + ACCEPTED, shipment+trip+escrow created |
| TC-M08-10 | Owner accept (ON_HOLD) | 200 + ACCEPTED, jobs cancelled |
| TC-M08-11 | Owner reject | 200 + REJECTED, EVT-12 |
| TC-M08-12 | Owner hold (Will Be Back Soon) | 200 + ON_HOLD, holdExpiresAt, jobs scheduled |
| TC-M08-13 | Owner hold (already used) | 409 ERR-REQ-HOLD_USED |
| TC-M08-14 | Hold expiry (JOB-02) | EXPIRED, EVT-13, N-05 |
| TC-M08-15 | Response window expiry (JOB-03) | EXPIRED, EVT-13, N-05 |
| TC-M08-16 | Customer cancel (REQUESTED) | 200 + CANCELLED, CP-1 |
| TC-M08-17 | Customer cancel (ON_HOLD) | 200 + CANCELLED, CP-1 |
| TC-M08-18 | FTL accept auto-declines others | Other requests → AUTO_DECLINED, EVT-15 |
| TC-M08-19 | PTL accept reduces capacity | remaining_kg reduced |
| TC-M08-20 | Counter-offer (3 rounds) | Works, JOB-27 expiry |
| TC-M08-21 | Driver ack timeout (JOB-20) | Owner notified to reassign |
| TC-M08-22 | Re-offer after owner cancel | Alternatives suggested to customer |
| TC-M08-23 | Pre-check quote | 200 + vehicle suggestion, price breakdown |

---

## 12. Traceability

| Requirement | API | Table | Event | Job | Test |
|-------------|-----|-------|-------|-----|------|
| FR-18 | API-REQ-01 | T-booking_requests | - | - | TC-M08-01 |
| FR-19 | API-REQ-01 | T-shipment_stops | - | - | TC-M08-01 |
| FR-20 | API-REQ-01 | T-shipment_stops | - | - | TC-M08-01 |
| FR-21 | API-REQ-09 | - | - | - | TC-M08-23 |
| FR-22 | API-REQ-09 | - | - | - | TC-M08-23 |
| FR-23 | API-REQ-01 | T-booking_requests | - | JOB-22 | - |
| FR-24 | API-REQ-01 | T-booking_requests.photos | - | - | - |
| FR-25 | API-REQ-01 | T-booking_requests.consignee_* | - | - | - |
| FR-26 | API-TRP-24 | T-booking_requests | - | - | - |
| FR-27 | API-REQ-01 | T-booking_requests.insurance_opt_in | - | - | - |
| FR-32 | API-LST-06 | - | - | - | - |
| FR-33 | API-REQ-04, API-TRP-03 | - | - | - | - |
| FR-34 | API-TRP-04 | - | - | JOB-20 | - |
| FR-35 | API-TRP-26 | - | - | JOB-21 | - |
| FR-108 | API-REQ-01 | T-booking_requests | EVT-09 | - | TC-M08-01 |
| FR-109 | API-REQ-01, 09 | T-booking_requests | - | - | TC-M08-02 to 06 |
| FR-110 | API-REQ-03, 04, 05 | T-booking_requests | EVT-09..15 | - | TC-M08-09 to 13 |
| FR-111 | API-REQ-04 | - | EVT-11 | - | TC-M08-09 |
| FR-121 | API-REQ-01 | T-booking_requests | - | - | - |
| FR-124 | API-REQ-04 | - | EVT-11 | - | TC-M08-09 |
| FR-125 | API-REQ-02, 03 | - | - | - | - |
| FR-126 | API-REQ-04 | T-listings | EVT-15 | - | TC-M08-18 |
| FR-127 | - | T-booking_requests | EVT-13 | JOB-02,03 | TC-M08-14,15 |
| FR-132 | - | - | EVT-09 | - | - |
| FR-133 | - | - | EVT-11..15 | - | - |
| FR-135 | API-REQ-04,05,06 | - | EVT-10..12 | - | TC-M08-09..13 |
| FR-136 | API-REQ-06 | T-booking_requests | EVT-10 | - | TC-M08-12 |
| FR-137 | API-REQ-06 | T-booking_requests.hold_used | - | - | TC-M08-13 |
| FR-138 | - | - | EVT-10 | - | - |
| FR-139 | - | - | EVT-10 | JOB-01 | - |
| FR-140 | - | - | EVT-13 | JOB-02,03 | TC-M08-14,15 |
| FR-141 | API-REQ-04 | T-listings | EVT-15 | - | TC-M08-18 |
| FR-142 | API-REQ-05 | T-booking_requests.reject_reason_code | - | - | TC-M08-11 |
| FR-170 | API-REQ-01 | T-booking_requests.restricted_goods_declared | - | - | TC-M08-06 |
| FR-209 | API-REQ-01 | T-approvals | EVT-39 | - | TC-M08-07,08 |