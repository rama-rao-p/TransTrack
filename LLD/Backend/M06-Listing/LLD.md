# LLD: M06 Listing (Core Purpose 1) Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | M06 |
| Module Name | Listing (Vehicle Availability) |
| Purpose | Owners publish vehicles ready for transport with material, quantity and price; customers search them |
| Requirements | FR-90 – FR-107, FR-113, FR-120, FR-164 (ranking), FR-218 (featured) |
| Web Screens | WS-OWN-05, WS-OWN-06, WS-OWN-07, WS-CUS-02, WS-CUS-03 |
| APIs | API-LST-01 … API-LST-10 |
| Tables | T-listings, T-listing_materials, T-listing_routes, T-saved_searches |
| Events | EVT-05 ListingPublished, EVT-06 ListingStatusChanged |
| Jobs | JOB-04 ListingExpiryJob |
| Config | CFG-15 |
| Errors | ERR-LST-VEHICLE_NOT_VERIFIED, ERR-LST-ACTIVE_BOOKING, ERR-LST-INVALID_WINDOW |

---

## 2. Business Rules

### 2.1 Listing Fields (T-listings)
- `id, owner_id, vehicle_id, listing_type {REGULAR, RETURN_LOAD}, source_trip_id, load_type {FTL, PTL}`
- `capacity_kg, capacity_m3, capacity_packages, remaining_kg, remaining_m3`
- `price_model {PER_TRIP, PER_TON, PER_KM, PER_PACKAGE}, price_amount, negotiable`
- `includes_loading, includes_toll, includes_tax`
- `available_location geography(Point), available_address, available_from, available_until`
- `pickup_radius_km, any_destination, driver_id, status, featured_until, version`

### 2.2 Listing Status Machine
```
DRAFT → PENDING_REVIEW (first listing / flagged) → ACTIVE ⇄ PAUSED → BOOKED (FTL full) → EXPIRED / DELETED
```

### 2.3 Business Rules
1. **6-Point Owner Availability Gate (FR-104):** Newly registered vehicles start as `UNAVAILABLE` and are hidden from Customers. Publishing or activating a listing (`Make Available`) checks all 6 requirements—(a) **RC, Insurance, Permit, Fitness, and PUC** are `APPROVED` and valid, (b) an **`ACTIVE` Driver** is linked (`vehicle_driver_links`), (c) **Driver KYC is `APPROVED`** (not `SUSPENDED` or `EXPIRED`), (d) **current vehicle location** is set, (e) **`FTL`/`PTL`** is selected, and (f) **freight rate and capacity** are configured—returning exact `missingRequirements[]` if any check fails. On **Unavailable** toggle: blocks transition for `FTL` if `BOOKED`/`ON_TRIP` (and hides `FTL` once `BOOKED`); for `PTL`, pauses new bookings (`PAUSED`) while allowing existing shipments to finish. On document expiry (`JOB-08`), marks document `EXPIRED`, sets `vehicles.is_verified = FALSE`, and pauses active listings until renewed documents are approved.
2. Materials: ≥ 1 from MATERIAL_TYPE (FR-92). Quantity > 0 and ≤ vehicle capacity (FR-93, FR-189)
3. PTL: `remaining_*` reduced when request accepted, stays ACTIVE until 0 (FR-94)
4. `available_until` > `available_from`. JOB-04 expires listings at `available_until` (FR-103)
5. Listing with accepted booking cannot be deleted (FR-101): ERR-LST-ACTIVE_BOOKING
6. Public view masks vehicle number (e.g., `TS09 ** **12`) (FR-91)
7. Search (FR-105, FR-106): PostGIS `ST_DWithin` + filters (date, material, remaining ≥ qty, vehicle type, load type, price, destination). Sort by price, distance, rating, available time. Ranking = match score → featured (FR-218) → reliability score (FR-164)
8. Return-load listings show badge "Return Load – Available Now / Arriving Soon" (FR-120)
9. Saved searches (FR-113): on EVT-05, matching saved searches trigger N-20
10. Bulk listing (FR-102, W17): select many vehicles with common fields → one listing each

---

## 3. Class Diagram

```
com.transtrack.core.listing/
├── api/
│   ├── ListingController.java
│   ├── dto/
│   │   ├── ListingRequest.java
│   │   ├── ListingResponse.java
│   │   ├── ListingSearchRequest.java
│   │   ├── ListingSearchResponse.java
│   │   ├── ListingPublicResponse.java
│   │   ├── SavedSearchRequest.java
│   │   ├── BulkListingRequest.java
│   │   └── RenewListingRequest.java
│   └── OpenAPI annotations
├── application/
│   ├── CreateListingUseCase.java
│   ├── UpdateListingUseCase.java
│   ├── PauseActivateListingUseCase.java
│   ├── DeleteListingUseCase.java
│   ├── SearchListingsUseCase.java
│   ├── GetListingUseCase.java
│   ├── AssignDriverToListingUseCase.java
│   ├── RenewListingUseCase.java
│   ├── BulkCreateListingsUseCase.java
│   └── ManageSavedSearchesUseCase.java
├── domain/
│   ├── Listing.java (Entity)
│   ├── ListingType.java (Enum: REGULAR, RETURN_LOAD)
│   ├── LoadType.java (Enum: FTL, PTL)
│   ├── PriceModel.java (Enum: PER_TRIP, PER_TON, PER_KM, PER_PACKAGE)
│   ├── ListingStatus.java (Enum: DRAFT, PENDING_REVIEW, ACTIVE, PAUSED, BOOKED, EXPIRED, DELETED)
│   ├── ListingMaterial.java (Entity)
│   ├── ListingRoute.java (Entity)
│   ├── SavedSearch.java (Entity)
│   ├── ListingPolicy.java (Domain service for validation)
│   ├── SearchRankingService.java (Domain service for ranking)
│   └── ListingStateMachine.java
├── infrastructure/
│   ├── ListingRepository.java (JPA)
│   ├── ListingMaterialRepository.java (JPA)
│   ├── ListingRouteRepository.java (JPA)
│   ├── SavedSearchRepository.java (JPA)
│   ├── ListingSearchRepository.java (Custom PostGIS queries)
│   └── RedisListingCache.java
├── events/
│   ├── ListingPublishedEvent.java
│   └── ListingStatusChangedEvent.java
├── jobs/
│   └── ListingExpiryJob.java
└── package-info.java (@ApplicationModule)
```

---

## 4. API Specifications

### 4.1 API-LST-01: Create Listing
```yaml
api_id: API-LST-01
name: Create Listing
method: POST
path: /api/v1/listings
roles: [OWNER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  vehicleId: uuid (required)
  listingType: enum [REGULAR, RETURN_LOAD] (default REGULAR)
  sourceTripId: uuid (optional, for RETURN_LOAD)
  loadType: enum [FTL, PTL] (required)
  capacityKg: integer (required)
  capacityM3: number (required)
  capacityPackages: integer (optional)
  priceModel: enum [PER_TRIP, PER_TON, PER_KM, PER_PACKAGE] (required)
  priceAmount: number (required)
  negotiable: boolean (default false)
  includesLoading: boolean
  includesToll: boolean
  includesTax: boolean
  materials: array of string (material codes, required, ≥1)
  routes: array of string (city codes, optional)
  anyDestination: boolean (default false)
  availableLocation: {lat, lng} (required)
  availableAddress: string (optional)
  availableFrom: timestamptz (required)
  availableUntil: timestamptz (optional)
  pickupRadiusKm: integer (default CFG-16)
  driverId: uuid (optional)
  status: enum [DRAFT, ACTIVE] (default DRAFT)
validations:
  - vehicle belongs to caller and verified (ERR-LST-VEHICLE_NOT_VERIFIED)
  - materials exist in master data
  - quantity ≤ vehicle capacity
  - availableUntil > availableFrom (ERR-LST-INVALID_WINDOW)
  - if RETURN_LOAD: sourceTripId required, must be delivered trip of caller
effects:
  - create Listing + ListingMaterials + ListingRoutes
  - remaining_* = capacity_* initially
  - if status=ACTIVE: publish EVT-05, update vehicle status=LISTED (EVT-04)
response_200: { listingId, status, serverTime }
errors: [ERR-LST-VEHICLE_NOT_VERIFIED, ERR-LST-INVALID_WINDOW, ERR-VALIDATION, ERR-ACCESS-NOT_OWNER]
requirements: [FR-90 – FR-100, FR-116]
```

### 4.2 API-LST-02: My Listings
```yaml
api_id: API-LST-02
name: Get My Listings
method: GET
path: /api/v1/listings/mine
roles: [OWNER]
headers: { Authorization: Bearer <jwt> }
query_params:
  status: enum [DRAFT, PENDING_REVIEW, ACTIVE, PAUSED, BOOKED, EXPIRED, DELETED] (optional)
  page: int
  size: int
validations:
  - owner authenticated
effects:
  - return paginated listings with remaining capacity, request count
response_200: { listings: [...], page, size, total }
errors: []
requirements: [FR-101]
```

### 4.3 API-LST-03: View/Edit Listing
```yaml
api_id: API-LST-03
name: View / Edit Listing
method: GET/PUT
path: /api/v1/listings/{listingId}
roles: [OWNER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> (PUT) }
request_body (PUT):
  // Same as create but only editable fields
  priceAmount: number (optional)
  negotiable: boolean (optional)
  includesLoading: boolean (optional)
  includesToll: boolean (optional)
  includesTax: boolean (optional)
  availableUntil: timestamptz (optional)
  pickupRadiusKm: integer (optional)
  driverId: uuid (optional)
  status: enum [DRAFT, ACTIVE, PAUSED] (optional)
validations:
  - listing belongs to caller
  - if status=BOOKED: only driverId editable (ERR-LST-ACTIVE_BOOKING)
  - if FTL and BOOKED: cannot edit capacity/price
effects:
  - update listing
  - if status ACTIVE→PAUSED: publish EVT-06, vehicle status=AVAILABLE
  - if status PAUSED→ACTIVE: publish EVT-05, vehicle status=LISTED
response_200: { listingId, ... }
errors: [ERR-LST-ACTIVE_BOOKING, ERR-ACCESS-NOT_OWNER, ERR-VALIDATION]
requirements: [FR-101, FR-117]
```

### 4.4 API-LST-04: Pause/Activate/Delete Listing
```yaml
api_id: API-LST-04
name: Pause / Activate / Delete Listing
method: POST/DELETE
path: /api/v1/listings/{listingId}/pause  ·  /activate  ·  DELETE /api/v1/listings/{listingId}
roles: [OWNER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
validations:
  - listing belongs to caller
  - DELETE: status not BOOKED (ERR-LST-ACTIVE_BOOKING)
effects:
  - PAUSE: status=PAUSED, vehicle=AVAILABLE, EVT-06
  - ACTIVATE: status=ACTIVE, vehicle=LISTED, EVT-05
  - DELETE: status=DELETED, vehicle=AVAILABLE, EVT-06
response_200: { listingId, status, serverTime }
errors: [ERR-LST-ACTIVE_BOOKING, ERR-ACCESS-NOT_OWNER]
requirements: [FR-101]
```

### 4.5 API-LST-05: Bulk Listing
```yaml
api_id: API-LST-05
name: Bulk Create Listings
method: POST
path: /api/v1/listings/bulk
roles: [OWNER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  vehicleIds: array of uuid (required)
  commonFields: ListingRequest (without vehicleId)
  statuses: array of enum [DRAFT, ACTIVE] (per vehicle, default DRAFT)
validations:
  - all vehicles belong to caller and verified
  - vehicleIds length = statuses length
effects:
  - create one listing per vehicle with common fields
  - return array of listingIds
response_200: { listingIds: [...], serverTime }
errors: [ERR-LST-VEHICLE_NOT_VERIFIED, ERR-ACCESS-NOT_OWNER]
requirements: [FR-102]
```

### 4.6 API-LST-06: Search Listings
```yaml
api_id: API-LST-06
name: Geo Search Listings
method: GET
path: /api/v1/listings/search
roles: [CUSTOMER, OWNER, DRIVER, BIZ_ADMIN, BIZ_BOOKER, BIZ_APPROVER, BIZ_FINANCE, BIZ_VIEWER, PARTNER_API]
headers: { Authorization: Bearer <jwt> }
query_params:
  lat: number (required)
  lng: number (required)
  radiusKm: integer (default 50)
  material: string (optional)
  qtyKg: number (optional)
  qtyM3: number (optional)
  vehicleType: string (optional)
  loadType: enum [FTL, PTL] (optional)
  priceMin: number (optional)
  priceMax: number (optional)
  dateFrom: timestamptz (optional)
  dateTo: timestamptz (optional)
  destinationLat: number (optional)
  destinationLng: number (optional)
  returnLoadOnly: boolean (optional)
  sortBy: enum [PRICE, DISTANCE, RATING, AVAILABLE_TIME, MATCH_SCORE] (default MATCH_SCORE)
  page: int
  size: int
validations:
  - lat/lng valid
effects:
  - PostGIS ST_DWithin(available_location, point, radiusKm*1000)
  - filter: material IN listing.materials, remaining ≥ qty, loadType match, date overlap
  - if destination provided: filter routes or anyDestination
  - rank: match score (distance, direction, time, price) → featured → reliability score
  - cache results 30s in Redis
response_200: { listings: [...], page, size, total }
errors: [ERR-VALIDATION]
requirements: [FR-105, FR-106, FR-120]
```

### 4.7 API-LST-07: Listing Public Detail
```yaml
api_id: API-LST-07
name: Listing Detail (Public View)
method: GET
path: /api/v1/listings/{listingId}/public
roles: [CUSTOMER, OWNER, DRIVER, BIZ_ADMIN, BIZ_BOOKER, BIZ_APPROVER, BIZ_FINANCE, BIZ_VIEWER, PARTNER_API]
headers: { Authorization: Bearer <jwt> }
validations:
  - listing status ACTIVE or BOOKED
effects:
  - return listing with masked vehicle number (TS09 ** **12)
  - include owner badges, rating, reliability score band
response_200: { listingId, vehicle: {type, maskedNumber, capacity, bodyType, photos}, owner: {name, badges, rating, scoreBand}, materials, capacity, remaining, priceBreakdown, availability, routes, serverTime }
errors: [ERR-VALIDATION, ERR-ACCESS-NOT_OWNER]
requirements: [FR-107]
```

### 4.8 API-LST-08: Assign Driver to Listing
```yaml
api_id: API-LST-08
name: Assign Driver to Listing
method: PUT
path: /api/v1/listings/{listingId}/driver
roles: [OWNER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  driverId: uuid
validations:
  - listing belongs to caller
  - driver belongs to caller and verified
effects:
  - update listing.driverId
response_200: { listingId, driverId, serverTime }
errors: [ERR-ACCESS-NOT_OWNER, ERR-KYC-NOT_VERIFIED]
requirements: [FR-100]
```

### 4.9 API-LST-09: Renew Expired Listing
```yaml
api_id: API-LST-09
name: Renew Expired Listing
method: POST
path: /api/v1/listings/{listingId}/renew
roles: [OWNER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  availableFrom: timestamptz (required)
  availableUntil: timestamptz (required)
validations:
  - listing belongs to caller
  - listing status=EXPIRED
  - new dates valid
effects:
  - create new listing (clone) with new dates, status=DRAFT
  - notify owner (N-12)
response_200: { newListingId, serverTime }
errors: [ERR-ACCESS-NOT_OWNER, ERR-VALIDATION]
requirements: [FR-103]
```

### 4.10 API-LST-10: Saved Searches
```yaml
api_id: API-LST-10
name: Saved Searches
method: GET/POST/DELETE
path: /api/v1/saved-searches
roles: [CUSTOMER, OWNER, DRIVER, BIZ_ADMIN, BIZ_BOOKER, BIZ_APPROVER, BIZ_FINANCE, BIZ_VIEWER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> (POST/DELETE) }
request_body (POST):
  criteria: object (same as search params)
  alertEnabled: boolean (default true)
validations:
  - criteria valid
effects:
  - CRUD on T-saved_searches
  - POST: on EVT-05, matching searches trigger N-20 (JOB-16)
response_200: GET: { searches: [...] } / POST: { searchId, serverTime } / DELETE: { success: true }
errors: [ERR-VALIDATION]
requirements: [FR-113]
```

---

## 5. Database Schema (DDL)

```sql
-- V22__listing_listings.sql
CREATE TABLE listings (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    owner_id                uuid NOT NULL REFERENCES users(id),
    vehicle_id              uuid NOT NULL REFERENCES vehicles(id),
    listing_type            varchar(20) NOT NULL DEFAULT 'REGULAR',  -- REGULAR, RETURN_LOAD
    source_trip_id          uuid REFERENCES trips(id),
    load_type               varchar(10) NOT NULL,  -- FTL, PTL
    capacity_kg             integer NOT NULL,
    capacity_m3             numeric(10,2) NOT NULL,
    capacity_packages       integer,
    remaining_kg            integer NOT NULL,
    remaining_m3            numeric(10,2) NOT NULL,
    remaining_packages      integer,
    price_model             varchar(20) NOT NULL,  -- PER_TRIP, PER_TON, PER_KM, PER_PACKAGE
    price_amount            numeric(14,2) NOT NULL,
    negotiable              boolean NOT NULL DEFAULT false,
    includes_loading        boolean NOT NULL DEFAULT false,
    includes_toll           boolean NOT NULL DEFAULT false,
    includes_tax            boolean NOT NULL DEFAULT false,
    available_location      geography(Point, 4326) NOT NULL,
    available_address       text,
    available_from          timestamptz NOT NULL,
    available_until         timestamptz,
    pickup_radius_km        integer NOT NULL DEFAULT 25,
    any_destination         boolean NOT NULL DEFAULT false,
    driver_id               uuid REFERENCES drivers(id),
    status                  varchar(20) NOT NULL DEFAULT 'DRAFT',
    featured_until          timestamptz,
    version                 integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now(),
    updated_at              timestamptz NOT NULL DEFAULT now(),
    created_by              uuid,
    updated_by              uuid
);
CREATE INDEX ix_listings_geo ON listings USING GIST(available_location);
CREATE INDEX ix_listings_status_dates ON listings(status, available_from, available_until);
CREATE INDEX ix_listings_owner ON listings(owner_id);
CREATE INDEX ix_listings_vehicle ON listings(vehicle_id);

-- V23__listing_materials.sql
CREATE TABLE listing_materials (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    listing_id      uuid NOT NULL REFERENCES listings(id) ON DELETE CASCADE,
    material_code   varchar(50) NOT NULL REFERENCES master_data(code),
    version         integer NOT NULL DEFAULT 0
);
CREATE INDEX ix_listing_materials_listing ON listing_materials(listing_id);

-- V24__listing_routes.sql
CREATE TABLE listing_routes (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    listing_id      uuid NOT NULL REFERENCES listings(id) ON DELETE CASCADE,
    to_city_code    varchar(50) REFERENCES master_data(code),
    to_point        geography(Point, 4326),
    version         integer NOT NULL DEFAULT 0
);
CREATE INDEX ix_listing_routes_listing ON listing_routes(listing_id);

-- V25__saved_searches.sql
CREATE TABLE saved_searches (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id             uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    criteria_json       jsonb NOT NULL,
    alert_enabled       boolean NOT NULL DEFAULT true,
    version             integer NOT NULL DEFAULT 0,
    created_at          timestamptz NOT NULL DEFAULT now(),
    updated_at          timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_saved_searches_user ON saved_searches(user_id);
```

---

## 6. Events

### EVT-05: ListingPublished
```json
{
  "eventId": "uuid",
  "type": "ListingPublished",
  "occurredAt": "2026-12-07T10:30:00Z",
  "version": 1,
  "data": {
    "listingId": "uuid",
    "listingType": "REGULAR",
    "location": {"lat": 17.44, "lng": 78.35},
    "ownerId": "uuid",
    "materials": ["CEMENT", "STEEL"],
    "loadType": "FTL",
    "pricePerKm": 45.50
  }
}
```
- Topic: `listing-events`
- Producer: M06
- Consumers: M07 (matching), M06 (saved search JOB-16), M18 (price history)

### EVT-06: ListingStatusChanged
```json
{
  "eventId": "uuid",
  "type": "ListingStatusChanged",
  "occurredAt": "2026-12-07T10:30:00Z",
  "version": 1,
  "data": {
    "listingId": "uuid",
    "oldStatus": "ACTIVE",
    "newStatus": "PAUSED",
    "vehicleId": "uuid"
  }
}
```
- Topic: `listing-events`
- Producer: M06
- Consumers: M04 (vehicle status), M13 (notifications)

---

## 7. Jobs

### JOB-04: ListingExpiryJob
- **Schedule**: Every 1 minute
- **Action**: Find listings where `available_until < now` and status in (ACTIVE, PAUSED)
  - Set status=EXPIRED
  - Publish EVT-06
  - Notify owner (N-12)
  - For RETURN_LOAD: also notify with extend/return-empty options (FR-129)

---

## 8. Search Ranking Algorithm

```
Match Score = 
  40% × distance_score (1 - distance/radius) +
  30% × direction_score (towards preferred route/home) +
  20% × time_fit_score (available window overlap) +
  10% × price_score (within budget)

Final Ranking = 
  match_score DESC → 
  featured (featured_until > now) → 
  owner_reliability_score DESC
```

---

## 9. Configuration Parameters

| CFG Key | Default | Scope | Description |
|---------|---------|-------|-------------|
| CFG-15 | listing.default-validity | 72 h | Global | Default available_until if not provided |

---

## 10. Error Codes

| Code | HTTP | When |
|------|------|------|
| ERR-LST-VEHICLE_NOT_VERIFIED | 422 | Publish without verified vehicle/owner |
| ERR-LST-ACTIVE_BOOKING | 409 | Delete listing with accepted booking |
| ERR-LST-INVALID_WINDOW | 400 | available_until ≤ available_from |

---

## 11. Sequence Diagrams

### 11.1 Listing Creation & Search Flow
```mermaid
sequenceDiagram
    actor O as Owner
    actor C as Customer
    participant API as ListingController
    participant LR as ListingRepository
    participant KF as Kafka
    participant M07 as LoadBoardModule
    
    O->>API: POST /listings {vehicleId, materials, price, location, dates}
    API->>LR: Validate vehicle verified
    LR-->>API: OK
    API->>LR: Save Listing (ACTIVE)
    API->>KF: Publish ListingPublished
    KF->>M07: Match with open loads
    KF->>M06: Check saved searches (JOB-16)
    
    C->>API: GET /listings/search {lat, lng, radius, material, qty}
    API->>LR: PostGIS ST_DWithin + filters
    LR-->>API: Ranked results
    API-->>C: List + map view
```

### 11.2 PTL Capacity Reduction Flow
```mermaid
sequenceDiagram
    participant M08 as RequestModule
    participant LR as ListingRepository
    participant KF as Kafka
    
    M08->>LR: SELECT * FROM listings WHERE id=? FOR UPDATE
    LR-->>M08: Listing (PTL, remaining_kg=5000)
    M08->>LR: UPDATE listings SET remaining_kg=remaining_kg-2000 WHERE id=?
    M08->>LR: Check remaining_kg <= 0
    alt remaining > 0
        M08->>KF: Publish ListingStatusChanged (ACTIVE)
    else remaining = 0
        M08->>LR: UPDATE listings SET status=BOOKED WHERE id=?
        M08->>KF: Publish ListingStatusChanged (BOOKED)
    end
```

---

## 12. Test Cases

| Test ID | Scenario | Expected |
|---------|----------|----------|
| TC-M06-01 | Create listing (verified vehicle) | 200 + listingId, EVT-05 |
| TC-M06-02 | Create listing (unverified vehicle) | 422 ERR-LST-VEHICLE_NOT_VERIFIED |
| TC-M06-03 | Create listing (invalid dates) | 400 ERR-LST-INVALID_WINDOW |
| TC-M06-04 | Search listings (geo + filters) | 200 + ranked results |
| TC-M06-05 | Search shows return-load badge | Return Load badge on RETURN_LOAD listings |
| TC-M06-06 | PTL accept reduces capacity | remaining_kg reduced, stays ACTIVE |
| TC-M06-07 | FTL accept sets BOOKED | status=BOOKED, remaining=0 |
| TC-M06-08 | Delete listing (BOOKED) | 409 ERR-LST-ACTIVE_BOOKING |
| TC-M06-09 | Delete listing (ACTIVE) | 200, status=DELETED |
| TC-M06-10 | Pause/Activate listing | Status toggles, vehicle status updates |
| TC-M06-11 | Bulk create listings | Multiple listings created |
| TC-M06-12 | Saved search alert (JOB-16) | N-20 sent on new matching listing |
| TC-M06-13 | Listing expiry (JOB-04) | Status=EXPIRED, N-12 sent |
| TC-M06-14 | Renew expired listing | New listing cloned, DRAFT |
| TC-M06-15 | Public view masks vehicle number | TS09 ** **12 format |

---

## 13. Traceability

| Requirement | API | Table | Event | Job | Test |
|-------------|-----|-------|-------|-----|------|
| FR-90 | API-LST-01 | T-listings | EVT-05 | - | TC-M06-01 |
| FR-91 | API-LST-07 | T-listings | - | - | TC-M06-15 |
| FR-92 | API-LST-01 | T-listing_materials | - | - | TC-M06-01 |
| FR-93 | API-LST-01 | T-listings | - | - | TC-M06-01 |
| FR-94 | API-LST-01 | T-listings | - | - | TC-M06-06, 07 |
| FR-95 | API-LST-01 | T-listings | - | - | TC-M06-01 |
| FR-96 | API-LST-01 | T-listings | - | - | TC-M06-01 |
| FR-97 | API-LST-01 | T-listings | - | - | TC-M06-01 |
| FR-98 | API-LST-01 | T-listings | - | - | TC-M06-01 |
| FR-99 | API-LST-01 | T-listing_routes | - | - | TC-M06-01 |
| FR-100 | API-LST-08 | T-listings | - | - | - |
| FR-101 | API-LST-03, 04 | T-listings | EVT-06 | - | TC-M06-08, 09, 10 |
| FR-102 | API-LST-05 | T-listings | - | - | TC-M06-11 |
| FR-103 | API-LST-09 | T-listings | EVT-06 | JOB-04 | TC-M06-13, 14 |
| FR-104 | API-LST-01 | T-listings | - | - | TC-M06-02 |
| FR-105 | API-LST-06 | T-listings | - | - | TC-M06-04 |
| FR-106 | API-LST-06 | T-listings | - | - | TC-M06-04 |
| FR-107 | API-LST-07 | T-listings | - | - | TC-M06-05 |
| FR-113 | API-LST-10 | T-saved_searches | EVT-05 | JOB-16 | TC-M06-12 |
| FR-120 | API-LST-06 | T-listings | - | - | TC-M06-05 |
| FR-164 | API-LST-06 | T-listings | - | - | TC-M06-04 |
| FR-218 | API-LST-03, MON-02 | T-listings | - | - | TC-M06-04 |