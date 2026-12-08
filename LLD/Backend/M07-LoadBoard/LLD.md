# LLD: M07 Load Board & Quotes Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | M07 |
| Module Name | Load Board & Quotes |
| Purpose | Customers post Load Requirements; owners see matching loads and send quotes; matching engine for return loads |
| Requirements | FR-29, FR-112, FR-122, FR-123 |
| Web Screens | WS-CUS-05, WS-OWN-09 |
| APIs | API-LOAD-01 … API-LOAD-04 |
| Tables | T-load_requirements, T-quotes |
| Events | EVT-07 LoadPosted, EVT-08 QuoteSubmitted |

---

## 2. Business Rules

### 2.1 Load Requirement
- Fields: `material, qty, from(point), to(point), date window, budget, vehicle_type?`
- Status: `OPEN → QUOTED → BOOKED / EXPIRED / CANCELLED`

### 2.2 Matching Engine (FR-122)
For each ACTIVE listing (especially RETURN_LOAD), find OPEN loads where:
- Pickup within `pickup_radius_km`
- Date, material and capacity fit
- **Match score** = 40% distance to pickup + 30% direction towards owner's preferred route/home base + 20% time fit + 10% price fit

### 2.3 Quote Flow
- Quote = owner's price for a load (counts as acceptance at that price)
- Customer accepts quote → `API-LOAD-04` creates request already in `ACCEPTED` state → shipment (M10)

---

## 3. Class Diagram

```
com.transtrack.core.loadboard/
├── api/
│   ├── LoadBoardController.java
│   ├── dto/
│   │   ├── LoadRequirementRequest.java
│   │   ├── LoadRequirementResponse.java
│   │   ├── QuoteRequest.java
│   │   ├── QuoteResponse.java
│   │   └── MatchingLoadResponse.java
│   └── OpenAPI annotations
├── application/
│   ├── PostLoadRequirementUseCase.java
│   ├── GetMyLoadsUseCase.java
│   ├── GetMatchingLoadsUseCase.java
│   ├── SubmitQuoteUseCase.java
│   ├── AcceptQuoteUseCase.java
│   └── MatchingEngineUseCase.java
├── domain/
│   ├── LoadRequirement.java (Entity)
│   ├── LoadStatus.java (Enum: OPEN, QUOTED, BOOKED, EXPIRED, CANCELLED)
│   ├── Quote.java (Entity)
│   ├── QuoteStatus.java (Enum: PENDING, ACCEPTED, REJECTED, EXPIRED)
│   ├── MatchingEngine.java (Domain service)
│   ├── MatchScoreCalculator.java (Domain service)
│   └── LoadBoardPolicy.java
├── infrastructure/
│   ├── LoadRequirementRepository.java (JPA)
│   ├── QuoteRepository.java (JPA)
│   └── LoadSearchRepository.java (Custom PostGIS)
├── events/
│   ├── LoadPostedEvent.java
│   └── QuoteSubmittedEvent.java
├── jobs/
│   └── (none)
└── package-info.java (@ApplicationModule)
```

---

## 4. API Specifications

### 4.1 API-LOAD-01: Post Load Requirement
```yaml
api_id: API-LOAD-01
name: Post Load Requirement
method: POST
path: /api/v1/loads
roles: [CUSTOMER, BIZ_BOOKER, BIZ_ADMIN]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  material: string (required, material code)
  qtyKg: number (required)
  qtyM3: number (optional)
  fromPoint: {lat, lng} (required)
  fromAddress: string (optional)
  toPoint: {lat, lng} (required)
  toAddress: string (optional)
  dateFrom: timestamptz (required)
  dateTo: timestamptz (required)
  budget: number (optional)
  vehicleType: string (optional)
  specialHandling: array of enum [FRAGILE, PERISHABLE, HAZARDOUS]
validations:
  - material valid
  - qty > 0
  - dateTo > dateFrom
  - from/to within serviceable area
effects:
  - create T-load_requirements with status=OPEN
  - publish EVT-07
response_200: { loadId, status: OPEN, serverTime }
errors: [ERR-VALIDATION]
requirements: [FR-112]
```

### 4.2 API-LOAD-02: Get Loads
```yaml
api_id: API-LOAD-02
name: Get My Loads / Matching Loads
method: GET
path: /api/v1/loads/mine  ·  /api/v1/loads/matching
roles: [CUSTOMER, BIZ_BOOKER, BIZ_ADMIN] (mine) / [OWNER] (matching)
headers: { Authorization: Bearer <jwt> }
query_params:
  status: enum [OPEN, QUOTED, BOOKED, EXPIRED, CANCELLED] (optional)
  page: int
  size: int
validations:
  - caller authenticated
effects:
  - /mine: return customer's loads with quotes
  - /matching: run matching engine, return loads with match score
response_200: { loads: [{ loadId, material, qty, from, to, dates, budget, status, quotes: [...], matchScore? }], page, size, total }
errors: []
requirements: [FR-112, FR-122]
```

### 4.3 API-LOAD-03: Submit Quote
```yaml
api_id: API-LOAD-03
name: Owner Submits Quote
method: POST
path: /api/v1/loads/{loadId}/quotes
roles: [OWNER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  listingId: uuid (required, the listing offering the quote)
  price: number (required)
  validUntil: timestamptz (required)
validations:
  - load status=OPEN
  - listing belongs to caller, status=ACTIVE
  - listing capacity ≥ load qty
  - listing material matches load material
effects:
  - create Quote with status=PENDING
  - update load status=QUOTED
  - publish EVT-08
response_200: { quoteId, status: PENDING, serverTime }
errors: [ERR-VALIDATION, ERR-ACCESS-NOT_OWNER]
requirements: [FR-29]
```

### 4.4 API-LOAD-04: Accept Quote
```yaml
api_id: API-LOAD-04
name: Customer Accepts Quote
method: POST
path: /api/v1/loads/{loadId}/quotes/{quoteId}/accept
roles: [CUSTOMER, BIZ_BOOKER, BIZ_ADMIN]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
validations:
  - load belongs to caller (or company)
  - quote status=PENDING, not expired
  - load status=OPEN or QUOTED
effects:
  - quote status=ACCEPTED
  - load status=BOOKED
  - create BookingRequest in ACCEPTED state (M08) with request_type=BOOKING
  - create Shipment + Trip (M10)
  - create Escrow PENDING (M14)
  - other quotes on this load → REJECTED
response_200: { requestId, shipmentId, tripId, serverTime }
errors: [ERR-VALIDATION, ERR-ACCESS-NOT_OWNER]
requirements: [FR-29]
```

---

## 5. Database Schema (DDL)

```sql
-- V26__loadboard_load_requirements.sql
CREATE TABLE load_requirements (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    customer_id         uuid NOT NULL REFERENCES users(id),
    company_id          uuid REFERENCES companies(id),
    material            varchar(50) NOT NULL REFERENCES master_data(code),
    qty_kg              numeric(12,2) NOT NULL,
    qty_m3              numeric(10,2),
    from_point          geography(Point, 4326) NOT NULL,
    from_address        text,
    to_point            geography(Point, 4326) NOT NULL,
    to_address          text,
    date_from           timestamptz NOT NULL,
    date_to             timestamptz NOT NULL,
    budget              numeric(14,2),
    vehicle_type        varchar(30),
    special_handling    varchar(20)[],
    status              varchar(20) NOT NULL DEFAULT 'OPEN',
    version             integer NOT NULL DEFAULT 0,
    created_at          timestamptz NOT NULL DEFAULT now(),
    updated_at          timestamptz NOT NULL DEFAULT now(),
    created_by          uuid,
    updated_by          uuid
);
CREATE INDEX ix_loads_customer ON load_requirements(customer_id);
CREATE INDEX ix_loads_geo ON load_requirements USING GIST(from_point);
CREATE INDEX ix_loads_status ON load_requirements(status);

-- V27__loadboard_quotes.sql
CREATE TABLE quotes (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    load_id             uuid NOT NULL REFERENCES load_requirements(id),
    owner_id            uuid NOT NULL REFERENCES users(id),
    listing_id          uuid NOT NULL REFERENCES listings(id),
    price               numeric(14,2) NOT NULL,
    valid_until         timestamptz NOT NULL,
    status              varchar(20) NOT NULL DEFAULT 'PENDING',
    version             integer NOT NULL DEFAULT 0,
    created_at          timestamptz NOT NULL DEFAULT now(),
    updated_at          timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_quotes_load ON quotes(load_id);
CREATE INDEX ix_quotes_owner ON quotes(owner_id);
CREATE INDEX ix_quotes_listing ON quotes(listing_id);
```

---

## 6. Events

### EVT-07: LoadPosted
```json
{
  "eventId": "uuid",
  "type": "LoadPosted",
  "occurredAt": "2026-12-07T10:30:00Z",
  "version": 1,
  "data": {
    "loadId": "uuid",
    "customerId": "uuid",
    "material": "CEMENT",
    "qtyKg": 10000,
    "fromPoint": {"lat": 17.44, "lng": 78.35},
    "toPoint": {"lat": 13.08, "lng": 80.27},
    "dateFrom": "2026-12-08T06:00:00Z",
    "dateTo": "2026-12-08T18:00:00Z"
  }
}
```
- Topic: `load-events`
- Producer: M07
- Consumers: M07 (matching), M13 (N-21 notification)

### EVT-08: QuoteSubmitted
```json
{
  "eventId": "uuid",
  "type": "QuoteSubmitted",
  "occurredAt": "2026-12-07T10:30:00Z",
  "version": 1,
  "data": {
    "loadId": "uuid",
    "quoteId": "uuid",
    "ownerId": "uuid",
    "listingId": "uuid",
    "price": 45000
  }
}
```
- Topic: `load-events`
- Producer: M07
- Consumers: M13 (notification to customer)

---

## 7. Matching Engine Algorithm

```java
// MatchingEngine.findMatches(listing)
public List<MatchingLoad> findMatches(Listing listing) {
    // 1. Find OPEN loads within pickup_radius_km of listing.available_location
    // 2. Filter: date overlap, material match, capacity fit, vehicle type
    // 3. Calculate match score:
    //    distanceScore = 1 - (distance / pickupRadiusKm)  [0-1]
    //    directionScore = cosine similarity between listing.preferredDirection and load.direction [0-1]
    //    timeScore = overlapHours / load.windowHours [0-1]
    //    priceScore = 1 - abs(listing.price - load.budget) / load.budget [0-1]
    //    matchScore = 0.40*distanceScore + 0.30*directionScore + 0.20*timeScore + 0.10*priceScore
    // 4. Return sorted by matchScore DESC
}
```

---

## 8. Test Cases

| Test ID | Scenario | Expected |
|---------|----------|----------|
| TC-M07-01 | Post load requirement | 200 + loadId, EVT-07 |
| TC-M07-02 | Get my loads | 200 + paginated loads |
| TC-M07-03 | Get matching loads (owner) | 200 + loads with matchScore |
| TC-M07-04 | Submit quote (valid) | 200 + quoteId, EVT-08 |
| TC-M07-05 | Submit quote (capacity mismatch) | 400 ERR-VALIDATION |
| TC-M07-06 | Accept quote | 200 + requestId, shipment, trip, escrow |
| TC-M07-07 | Accept quote (expired) | 400 ERR-VALIDATION |
| TC-M07-08 | Multiple quotes on load | Only accepted one wins, others REJECTED |
| TC-M07-09 | Matching score calculation | Correct weighted score |

---

## 9. Traceability

| Requirement | API | Table | Event | Test |
|-------------|-----|-------|-------|------|
| FR-29 | API-LOAD-02, 03, 04 | T-load_requirements, T-quotes | EVT-08 | TC-M07-03 to 08 |
| FR-112 | API-LOAD-01, 02 | T-load_requirements | EVT-07 | TC-M07-01, 02 |
| FR-122 | API-LOAD-02 (matching) | T-load_requirements | - | TC-M07-03, 09 |
| FR-123 | API-LOAD-02 | T-load_requirements | - | TC-M07-09 |