# User Stories: Marketplace, Trips & Live Tracking (`M06`–`M13`)

**Project:** TransTrack — 100% Open-Source Goods Transport & Vehicle Booking Platform  
**Scope:** 3-Layer Marketplace (`M06-Listing`, `M07-LoadBoard`, `M08-Request`, `M09-ReturnLoad`), Trip Execution & Live Tracking (`M10-Trip`, `M11-Tracking`, `M12-Incidents`), and Notifications (`M13-Notifications`).  
**Source References:** [HLD.md](file:///d:/NewJavaProject/TransTrack/docs/HLD.md) | [LLD.md](file:///d:/NewJavaProject/TransTrack/docs/LLD.md) | [V003__marketplace_listings_requests_trips.sql](file:///d:/NewJavaProject/TransTrack/docs/db/migrations/V003__marketplace_listings_requests_trips.sql) | [V004__tracking_timescaledb_and_alerts.sql](file:///d:/NewJavaProject/TransTrack/docs/db/migrations/V004__tracking_timescaledb_and_alerts.sql)

---

## Summary Table

| Module | Story Count | Total Story Points | MVP (`P0`) Stories |
| :--- | :---: | :---: | :---: |
| `M06-Listing` | 4 | 15 | 2 |
| `M07-LoadBoard` | 3 | 11 | 1 |
| `M08-Request` | 4 | 21 | 3 |
| `M09-ReturnLoad` | 3 | 11 | 2 |
| `M10-Trip` | 4 | 16 | 3 |
| `M11-Tracking` | 4 | 24 | 2 |
| `M12-Incidents` | 3 | 11 | 0 |
| `M13-Notifications` | 3 | 11 | 2 |
| **Total** | **28** | **120** | **15** |

---

## Module M06: Vehicle Listing (`M06-Listing`)

### `US-M06-01` — Publish `REGULAR` FTL/PTL Vehicle Listing
- **Story ID:** `US-M06-01`
- **Title & Priority:** Publish `REGULAR` FTL/PTL Vehicle Listing (`P0 - MVP`) | **Story Points:** `5` | **Target Portal/App:** Vehicle Owner Portal (`/owner`), Owner App
- **User Story:** As a `OWNER`, I want to publish an `FTL` or `PTL` availability listing for my verified vehicle with capacity, pricing model, location, and availability window, so that customers and business bookers can discover and book my vehicle.
  - **Acceptance Criteria:**
  - **Given** an authenticated `OWNER` with a vehicle onboarded by `ADMIN_OPS` (starting `UNAVAILABLE`) that passes all **6 Availability Validation checks**—(1) `RC_BOOK`, `INSURANCE`, `PERMIT`, `FITNESS`, and `PUC` are `APPROVED` and non-expired, (2) an `ACTIVE` Driver is linked (`vehicle_driver_links`), (3) Driver KYC is `APPROVED` (not `SUSPENDED` / `EXPIRED`) with non-expired DL, (4) current vehicle location is available, (5) `FTL` or `PTL` is selected, and (6) freight rate & capacity are configured,
  - **When** the owner clicks **Make Available** / submits `POST /api/v1/listings` (or `PATCH /api/v1/vehicles/{vehicleId}/availability`),
  - **Then** the Core Service inserts/activates a row in `listings` with `remaining_kg = capacity_kg`, `remaining_m3 = capacity_m3`, and `status = 'ACTIVE'`, updates `vehicles.status = 'LISTED'`, publishes `ListingPublishedEvent` (`EVT-05`) to Kafka, and makes the vehicle visible to Customers (`201 Created`).
  - **Given** any of the 6 checks fail (including any document marked `EXPIRED` by `JOB-08`),
  - **When** the owner attempts to publish or make available,
  - **Then** the Core Service rejects with `422 Unprocessable Entity` (`ERR-FLT-AVAILABILITY_REQUIREMENTS_MISSING`) returning the exact `missingRequirements[]` list, and `UNAVAILABLE` / expired vehicles never display to Customers.
- **Step-by-Step User & System Flow:**
  1. Authenticated `OWNER` navigates to `/owner/listings/new` (or taps **Publish Listing** in the Owner App) and selects a vehicle from their fleet dropdown (pre-filtered or badged with verification status).
  2. Owner chooses `load_type` (`FTL` or `PTL`), enters `capacity_kg`, `capacity_m3`, selects `price_model` (`PER_TRIP`, `PER_TON`, `PER_KM`, `PER_PACKAGE`) and `price_amount`, pins `available_location` on the Leaflet/MapLibre OSM map (or uses vehicle `home_base_point`), selects `available_from` / `available_until` timestamps, and optionally configures `listing_materials` and `listing_routes` waypoints.
  3. Client validates form fields, generates a UUID `Idempotency-Key`, disables the **Publish Listing** button (`Publishing...`), and sends `POST /api/v1/listings`.
  4. `ListingController` (`com.transtrack.core.listing`) verifies JWT `OWNER` role, checks Redis idempotency cache for `Idempotency-Key`, and invokes `PublishListingUseCase`.
  5. Inside `@Transactional`, Core Service loads `vehicles` (`WHERE id = :vehicleId AND owner_id = :ownerId`), verifies `is_verified = TRUE` (`422 ERR-LST-VEHICLE_NOT_VERIFIED` if false) and `status = 'AVAILABLE'` (`409 ERR-LST-VEHICLE_NOT_AVAILABLE` if not available), and verifies `available_until > available_from`.
  6. Core Service inserts into `listings` (`remaining_kg = capacity_kg`, `remaining_m3 = capacity_m3`, `status = 'ACTIVE'` or `'PENDING_REVIEW'` if first listing/flagged), inserts optional `listing_materials` and `listing_routes` rows, and updates `vehicles.status = 'LISTED'` (incrementing `vehicles.version`).
  7. Core Service invalidates matching Redis search cache entries, publishes `ListingPublishedEvent` (`EVT-05`) to Kafka, stores the response in Redis under the `Idempotency-Key`, and returns `201 Created`.
  8. UI displays a success banner (`"Your vehicle listing is now live"`) and redirects to `/owner/listings/{listingId}`.
- **UI/UX & Client Validation Rules:**
  - **Route:** `/owner/listings/new` (Web) | Owner App -> **New Listing** screen.
  - **Controls:** Vehicle selector, `FTL`/`PTL` segmented toggle, numeric inputs for `capacity_kg` (`> 0`, integer) and `capacity_m3` (`> 0`, up to 2 decimals), `price_model` dropdown, currency input `price_amount` (`>= 0`), OSM map pin picker, `available_from`/`available_until` datetime pickers, optional material restrictions & route waypoints.
  - **Inline Validation:** `"Select a verified vehicle"`, `"Capacity must be greater than 0"`, `"Available until must be after Available from"`, `"Price cannot be negative"`.
  - **Loading & Error Display:** Button disabled with spinner during submission. Backend `422` (`ERR-LST-VEHICLE_NOT_VERIFIED`) maps to `"This vehicle must complete KYC verification before listing."` Never expose raw `ERR-*` codes or `traceId` to end users.
- **API Contract & Error Handling:**
  - **Endpoint:** `POST /api/v1/listings` | **Auth/Roles:** Bearer JWT, `OWNER` | **Headers:** `Idempotency-Key: <uuid>` (required)
  - **Request Payload:** `{ "vehicleId": "uuid", "driverId": "uuid|null", "listingType": "REGULAR", "loadType": "FTL|PTL", "capacityKg": 10000, "capacityM3": 45.50, "priceModel": "PER_TRIP|PER_TON|PER_KM|PER_PACKAGE", "priceAmount": 25000.00, "availableLocation": { "lat": 19.0760, "lng": 72.8777 }, "availableFrom": "ISO-8601", "availableUntil": "ISO-8601", "materials": [{ "materialCode": "string", "isAllowed": true, "notes": "string" }], "routes": [{ "seqNo": 1, "pointType": "ORIGIN|WAYPOINT|DESTINATION", "lat": 19.0760, "lng": 72.8777, "cityName": "string", "estimatedArrival": "ISO-8601" }] }`
  - **Response (`201 Created`):** `{ "listingId": "uuid", "vehicleId": "uuid", "status": "ACTIVE|PENDING_REVIEW", "remainingKg": 10000, "remainingM3": 45.50, "version": 0 }`
  - **Error Responses (`{ "code", "message", "traceId" }`):** `400` (missing/invalid fields or missing `Idempotency-Key`), `401` (unauthenticated), `403` (not `OWNER` or not vehicle owner), `404` (vehicle not found), `409` (vehicle not `AVAILABLE` or idempotency conflict), `422` (`ERR-LST-VEHICLE_NOT_VERIFIED`), `429` (rate limit exceeded).
- **Database, Cache & Event Specifications:**
  - **PostgreSQL/PostGIS Tables:** `listings` (`id`, `owner_id`, `vehicle_id`, `listing_type`, `load_type`, `capacity_kg > 0`, `capacity_m3 > 0`, `remaining_kg >= 0`, `remaining_m3 >= 0`, `price_model`, `price_amount >= 0`, `available_location GEOGRAPHY(Point,4326)`, `available_from`, `available_until`, `status`, `version` `@Version`), `listing_materials` (`UNIQUE (listing_id, material_code)`), `listing_routes` (`UNIQUE (listing_id, seq_no)`), `vehicles` (`status` -> `'LISTED'`, `version` `@Version`).
  - **Redis Keys:** `idem:listings:create:{ownerId}:{idempotencyKey}` (TTL `24h`), invalidates `search:listings:*` cache keys.
  - **Kafka Events:** Publishes `EVT-05` (`ListingPublishedEvent`) with `{ listingId, ownerId, vehicleId, listingType, loadType, status }`.

---

### `US-M06-02` — Spatial Search for Active Listings with OSRM Route Distance
- **Story ID:** `US-M06-02`
- **Title & Priority:** Spatial Search for Active Listings with OSRM Route Distance (`P0 - MVP`) | **Story Points:** `5` | **Target Portal/App:** Customer Portal (`/customer`), Business Portal (`/business`), Customer App
- **User Story:** As a `CUSTOMER` or `BIZ_BOOKER`, I want to search for active vehicle listings near my pickup point with sufficient remaining capacity and see OSRM road distance and duration, so that I can compare options and send an accurate booking request.
- **Acceptance Criteria:**
  - **Given** active listings exist in `listings` with `status = 'ACTIVE'`,
  - **When** the user calls `GET /api/v1/listings/search?lat=...&lng=...&qty_kg=500` (with optional drop coordinates),
  - **Then** the Core Service queries PostgreSQL/PostGIS using `ST_DWithin` on `idx_listings_geo_active` (`available_location`) filtered by `status = 'ACTIVE'` and `remaining_kg >= qty_kg`,
  - **And** calls open-source `OSRM` (`GET /route/v1/driving/{pickup};{drop}`) to compute `distance_km` and `duration_min`, returning `200 OK` with matching listings and route metrics.
- **Step-by-Step User & System Flow:**
  1. `CUSTOMER` or `BIZ_BOOKER` enters pickup location (and optional drop location) and required cargo weight `qty_kg` (and optional `qty_m3`, radius) on `/customer/search` or `/business/search` (or Customer App).
  2. Client validates coordinates and positive `qty_kg`, shows skeleton loaders, and calls `GET /api/v1/listings/search`.
  3. `ListingController` delegates to `SearchListingsUseCase`.
  4. `SearchListingsUseCase` checks Redis search cache for the normalized query key; on cache miss, executes PostGIS query against `listings` using `ST_DWithin(available_location, ST_MakePoint(:lng, :lat)::geography, :radiusMeters)` leveraging partial GiST index `idx_listings_geo_active` (`WHERE status = 'ACTIVE'`), filtering `remaining_kg >= :qtyKg` and `available_until > NOW()`.
  5. When drop coordinates (`drop_lat`, `drop_lng`) are provided, Core Service calls `OSRM` (`GET /route/v1/driving/{pickupLng},{pickupLat};{dropLng},{dropLat}?overview=false`) to obtain road `distance_km` and `duration_min`.
  6. Results are cached in Redis (short TTL) and returned as `200 OK` with paginated listing cards + route metrics.
  7. UI renders listing cards alongside Leaflet/MapLibre OSM pins, showing remaining capacity, pricing model, and OSRM road distance/duration.
- **UI/UX & Client Validation Rules:**
  - **Route:** `/customer/search`, `/business/search` (Web) | Customer App -> **Find Vehicles**.
  - **Controls:** Pickup/Drop address autocomplete (OSM Nominatim), numeric `qty_kg` (`> 0`), optional `qty_m3` (`> 0`), radius slider (default e.g. 50 km).
  - **Inline Validation:** `"Enter a valid pickup location"`, `"Cargo weight must be greater than 0 kg"`.
  - **Loading & Empty States:** Skeleton cards while searching; empty state `"No active vehicles found near this pickup point. Try increasing your search radius."` Never show raw error codes or `traceId`.
- **API Contract & Error Handling:**
  - **Endpoint:** `GET /api/v1/listings/search` | **Auth/Roles:** Bearer JWT, `CUSTOMER`, `BIZ_*` (also `PARTNER_API` per `US-M07-03`)
  - **Query Params:** `lat` (double, required), `lng` (double, required), `qty_kg` (integer > 0, required), `qty_m3` (decimal > 0, optional), `drop_lat` (double, optional), `drop_lng` (double, optional), `radius_km` (integer, optional), `page` / `size`.
  - **Response (`200 OK`):** `{ "items": [{ "listingId": "uuid", "vehicleId": "uuid", "listingType": "REGULAR|RETURN_LOAD", "loadType": "FTL|PTL", "remainingKg": 5000, "remainingM3": 20.00, "priceModel": "PER_TRIP", "priceAmount": 18000.00, "availableLocation": { "lat": 19.07, "lng": 72.87 }, "availableFrom": "ISO-8601", "availableUntil": "ISO-8601", "distanceKm": 142.5, "durationMin": 195 }], "totalElements": 12, "page": 0, "size": 20 }`
  - **Error Responses (`{ "code", "message", "traceId" }`):** `400` (invalid lat/lng or non-positive `qty_kg`), `401`, `403`, `429` (rate limit).
- **Database, Cache & Event Specifications:**
  - **PostgreSQL/PostGIS:** `listings` queried via partial GiST index `idx_listings_geo_active` (`ON listings USING GIST (available_location) WHERE status = 'ACTIVE'`) joined with `vehicles` (`category_code`, `body_type_code`).
  - **Redis Keys:** `search:listings:{hash(params)}` (short TTL e.g. `60s`–`120s`).
  - **External OSS:** OSRM `GET /route/v1/driving/{pickup};{drop}`.

---

### `US-M06-03` — Pause, Resume, or Update an Active Listing
- **Story ID:** `US-M06-03`
- **Title & Priority:** Pause, Resume, or Update an Active Listing (`P1`) | **Story Points:** `3` | **Target Portal/App:** Vehicle Owner Portal (`/owner`), Owner App
- **User Story:** As a `OWNER`, I want to pause or resume my `ACTIVE` listing when my vehicle schedule changes, so that I do not receive unwanted booking requests while unavailable.
- **Acceptance Criteria:**
  - **Given** a listing owned by the `OWNER` with `listings.status = 'ACTIVE'` and no accepted FTL booking,
  - **When** the owner pauses the listing,
  - **Then** `listings.status` transitions from `ACTIVE` to `PAUSED` (incrementing `version` via JPA `@Version`) and `vehicles.status` transitions from `LISTED` back to `AVAILABLE` (if no other active listings exist for that vehicle).
  - **Given** a listing in `PAUSED` state whose `available_until` has not passed,
  - **When** the owner resumes the listing,
  - **Then** `listings.status` transitions from `PAUSED` to `ACTIVE` and `vehicles.status` transitions to `LISTED`.
- **Step-by-Step User & System Flow:**
  1. `OWNER` opens `/owner/listings` (or Owner App -> **My Listings**), selects an `ACTIVE` or `PAUSED` listing, and clicks **Pause Listing**, **Resume Listing**, or **Edit Details**.
  2. Client disables the action toggle/button and sends `PATCH /api/v1/listings/{id}` (or status action endpoint) with the target state/fields and `version`.
  3. Core Service verifies `OWNER` ownership of the listing and loads `listings` inside `@Transactional`.
  4. If listing is `BOOKED`, `EXPIRED`, or `DELETED`, Core Service rejects with `409 Conflict` (`ERR-LST-INVALID_STATE`).
  5. For Pause (`ACTIVE` -> `PAUSED`): updates `listings.status = 'PAUSED'` (JPA `@Version` incremented); checks if any other `ACTIVE` listing exists for `vehicle_id` and, if none, transitions `vehicles.status` from `LISTED` to `AVAILABLE`.
  6. For Resume (`PAUSED` -> `ACTIVE`): verifies `available_until > NOW()` (`422` if expired) and `vehicles.is_verified = TRUE`, updates `listings.status = 'ACTIVE'` and `vehicles.status = 'LISTED'`.
  7. Core Service invalidates `search:listings:*` in Redis and returns `200 OK` with updated listing state.
  8. UI updates the status badge (`PAUSED` / `ACTIVE`) and shows a confirmation toast.
- **UI/UX & Client Validation Rules:**
  - **Route:** `/owner/listings` and `/owner/listings/{id}` | Owner App -> **My Listings**.
  - **Controls:** **Pause** / **Resume** toggle button; disabled for `BOOKED` or `EXPIRED` listings with tooltip `"Booked or expired listings cannot be modified."`
  - **Validation:** If `available_until <= now` when resuming, show `"Cannot resume an expired listing. Please update the availability window first."`
- **API Contract & Error Handling:**
  - **Endpoint:** `PATCH /api/v1/listings/{id}` | **Auth/Roles:** Bearer JWT, `OWNER`
  - **Request Payload:** `{ "action": "PAUSE|RESUME|UPDATE", "priceAmount": 24000.00, "availableUntil": "ISO-8601", "version": 1 }`
  - **Response (`200 OK`):** `{ "listingId": "uuid", "status": "PAUSED|ACTIVE", "vehicleStatus": "AVAILABLE|LISTED", "version": 2 }`
  - **Error Responses (`{ "code", "message", "traceId" }`):** `400`, `401`, `403` (not listing owner), `404`, `409` (`BOOKED`/`EXPIRED` terminal state or `@Version` optimistic lock conflict), `422` (`available_until` in the past), `429`.
- **Database, Cache & Event Specifications:**
  - **PostgreSQL Tables:** `listings` (`status`, `version` `@Version`), `vehicles` (`status`, `version` `@Version`).
  - **Redis Keys:** Invalidates `search:listings:*` cache keys.

---

### `US-M06-04` — Automated Listing Expiry via Quartz Scheduler
- **Story ID:** `US-M06-04`
- **Title & Priority:** Automated Listing Expiry via Quartz Scheduler (`P1`) | **Story Points:** `2` | **Target Portal/App:** Core Service (Quartz Scheduler) & Vehicle Owner Portal (`/owner`)
- **User Story:** As a `OWNER`, I want my listings to automatically expire once `available_until` passes, so that stale availability is removed from the marketplace and my vehicle returns to `AVAILABLE`.
- **Acceptance Criteria:**
  - **Given** an `ACTIVE` listing whose `available_until <= NOW()`,
  - **When** Quartz executes `ListingExpiryJob` (`JOB-04`),
  - **Then** `listings.status` transitions from `ACTIVE` to `EXPIRED`, `vehicles.status` transitions from `LISTED` to `AVAILABLE`, and `EVT-06` is published to Kafka.
- **Step-by-Step User & System Flow:**
  1. Quartz Scheduler triggers `ListingExpiryJob` (`JOB-04`) in `com.transtrack.core.listing` on its configured schedule.
  2. Job queries `listings` for rows where `status IN ('ACTIVE', 'PAUSED')` and `available_until <= NOW()`.
  3. For each eligible listing inside a transaction, Core Service updates `listings.status = 'EXPIRED'` (terminal state, incrementing `@Version`).
  4. If `vehicles.status = 'LISTED'` and no other `ACTIVE` listing exists for `vehicle_id`, Core Service updates `vehicles.status = 'AVAILABLE'`.
  5. Core Service invalidates Redis search cache entries and publishes `EVT-06` (`ListingExpiredEvent`) to Kafka.
  6. When the `OWNER` views `/owner/listings`, the listing badge displays `EXPIRED` and the vehicle appears as `AVAILABLE`.
- **UI/UX & Client Validation Rules:**
  - **Route:** `/owner/listings` | Owner App -> **My Listings**.
  - **Display:** `EXPIRED` listings are shown with a muted gray badge (`Expired`), read-only controls, and a **Relist** shortcut (opens `/owner/listings/new` pre-filled).
- **API Contract & Error Handling:**
  - **Internal Job:** Quartz `ListingExpiryJob` (`JOB-04`) — no direct public HTTP endpoint. Any concurrent `PATCH /api/v1/listings/{id}` or `POST /api/v1/listings/{id}/requests` against an expired listing returns `409 Conflict` (`{ "code": "ERR-LST-EXPIRED", "message": "...", "traceId": "..." }`).
- **Database, Cache & Event Specifications:**
  - **PostgreSQL Tables:** `listings` (`status` -> `'EXPIRED'`, `available_until`, `version`), `vehicles` (`status` -> `'AVAILABLE'`).
  - **Quartz Job:** `JOB-04` (`ListingExpiryJob` in `com.transtrack.core.listing`).
  - **Kafka Events:** Publishes `EVT-06` (`ListingExpiredEvent`).
  - **Redis Keys:** Invalidates `search:listings:*`.

---

## Module M07: Load Board & Discovery (`M07-LoadBoard`)

### `US-M07-01` — Browse Marketplace Load Board with Multi-Criteria Filters
- **Story ID:** `US-M07-01`
- **Title & Priority:** Browse Marketplace Load Board with Multi-Criteria Filters (`P0 - MVP`) | **Story Points:** `5` | **Target Portal/App:** Customer Portal (`/customer`), Business Portal (`/business`), Customer App
- **User Story:** As a `CUSTOMER` or `BIZ_BOOKER`, I want to filter the Load Board by load type (`FTL`/`PTL`), vehicle category, body type, price model, availability window, and radius on an OpenStreetMap view, so that I can quickly find the best-fit vehicle.
- **Acceptance Criteria:**
  - **Given** the user opens the Load Board on React + Leaflet/OSM or Flutter MapLibre/OSM,
  - **When** the user applies filters for `load_type` (`FTL`/`PTL`), `category_code`, `body_type_code`, `price_model`, `available_from`/`available_until`, and PostGIS radius,
  - **Then** the Load Board displays matching `ACTIVE` listings (including `RETURN_LOAD` listings) with map pins, `remaining_kg`/`remaining_m3`, and pricing, utilizing Redis search result caching for fast repeat queries.
- **Step-by-Step User & System Flow:**
  1. `CUSTOMER` or `BIZ_BOOKER` opens the Load Board (`/customer/load-board` or `/business/load-board` or Customer App).
  2. User selects filter criteria (`load_type`, `category_code`, `body_type_code`, `price_model`, `available_from`, `available_until`, `radius_km`, `qty_kg`) and clicks **Apply Filters**.
  3. Client debounces filter changes, validates date range (`available_until >= available_from`), and calls `GET /api/v1/listings/search` with filter query parameters.
  4. `ListingController` checks Redis search cache (`search:listings:{filterHash}`); on miss, queries `listings` (`status = 'ACTIVE'`) joined with `vehicles` (`category_code`, `body_type_code`), applying PostGIS `ST_DWithin` on `idx_listings_geo_active`.
  5. Core Service caches the result page in Redis and returns `200 OK`.
  6. React + Leaflet/OSM (or Flutter + MapLibre/OSM) updates map markers (distinguishing `REGULAR` vs `RETURN_LOAD` badges) and renders the filtered list with `remaining_kg`, `remaining_m3`, and `price_amount`.
- **UI/UX & Client Validation Rules:**
  - **Route:** `/customer/load-board`, `/business/load-board` | Customer App -> **Load Board**.
  - **Controls:** Filter drawer/bar (`FTL`/`PTL` chips, Vehicle Category & Body Type multi-selects from `M05-MasterData`, Price Model select, Date Range picker, Radius slider), split List + Leaflet/OSM Map view.
  - **Validation:** `"End date must be after start date"`; **Clear Filters** button resets to default radius.
- **API Contract & Error Handling:**
  - **Endpoint:** `GET /api/v1/listings/search` | **Auth/Roles:** Bearer JWT, `CUSTOMER`, `BIZ_*`
  - **Query Params:** `lat`, `lng`, `qty_kg`, `radius_km`, `load_type` (`FTL|PTL`), `listing_type` (`REGULAR|RETURN_LOAD`), `category_code`, `body_type_code`, `price_model`, `available_from`, `available_until`, `page`, `size`.
  - **Response (`200 OK`):** Paginated list of matching `ACTIVE` listings with `vehicle` metadata (`categoryCode`, `bodyTypeCode`), `remainingKg`, `remainingM3`, `priceModel`, `priceAmount`, and `availableLocation`.
  - **Error Responses (`{ "code", "message", "traceId" }`):** `400` (malformed filter/date), `401`, `403`, `429`.
- **Database, Cache & Event Specifications:**
  - **PostgreSQL/PostGIS:** `listings` (`idx_listings_geo_active`, `status = 'ACTIVE'`) joined with `vehicles` (`category_code`, `body_type_code`).
  - **Redis Keys:** `search:listings:{filterHash}` (short TTL cache).

---

### `US-M07-02` — Owner Views Nearby Demand & Return-Load Opportunities
- **Story ID:** `US-M07-02`
- **Title & Priority:** Owner Views Nearby Demand & Return-Load Opportunities (`P1`) | **Story Points:** `3` | **Target Portal/App:** Vehicle Owner Portal (`/owner`), Owner App
- **User Story:** As a `OWNER`, I want to view open customer demand and return-load opportunities near my vehicle's `home_base_point` or current drop location, so that I can maximize fleet utilization and minimize empty runs.
- **Acceptance Criteria:**
  - **Given** an `OWNER` has vehicles in `AVAILABLE` or `AVAILABLE_FOR_RETURN_LOAD` status,
  - **When** the owner opens the Load Board demand view,
  - **Then** the system queries geospatial proximity using PostGIS `ST_DWithin` around the vehicle's `home_base_point` or latest `veh:{vehicleId}:loc` in Redis, showing matching open requests and suggested lanes.
- **Step-by-Step User & System Flow:**
  1. `OWNER` opens `/owner/demand` (or Owner App -> **Nearby Demand**) and selects a vehicle in `AVAILABLE` or `AVAILABLE_FOR_RETURN_LOAD` status.
  2. Client sends `GET /api/v1/load-board/demand?vehicleId={vehicleId}&radius_km=...`.
  3. Core Service verifies `OWNER` owns `vehicleId`, reads Redis `veh:{vehicleId}:loc` for the latest live GPS coordinates (falling back to `vehicles.home_base_point` if no live key exists).
  4. Core Service executes a PostGIS `ST_DWithin` query on `booking_requests.pickup_point` (`idx_booking_requests_pickup_geo`) for open demand matching vehicle capacity, returning `200 OK` with nearby demand cards and suggested lanes.
  5. UI plots open demand pins on the Leaflet/OSM map around the vehicle's anchor point.
- **UI/UX & Client Validation Rules:**
  - **Route:** `/owner/demand` | Owner App -> **Nearby Demand**.
  - **Controls:** Vehicle selector (showing current status badge), radius selector, Leaflet/OSM map with vehicle pin + demand pins.
  - **Empty State:** `"No open demand near this vehicle right now. Try expanding the radius."`
- **API Contract & Error Handling:**
  - **Endpoint:** `GET /api/v1/load-board/demand` | **Auth/Roles:** Bearer JWT, `OWNER`
  - **Query Params:** `vehicleId` (UUID, required), `radius_km` (integer, optional).
  - **Response (`200 OK`):** `{ "anchorPoint": { "lat": 19.07, "lng": 72.87, "source": "LIVE_LOC|HOME_BASE" }, "opportunities": [{ "requestId": "uuid", "qtyKg": 3000, "qtyM3": 12.0, "pickupPoint": { "lat": 19.10, "lng": 72.90 }, "distanceFromVehicleKm": 8.4, "offeredPrice": 15000.00 }] }`
  - **Error Responses (`{ "code", "message", "traceId" }`):** `400`, `401`, `403` (not vehicle owner), `404` (vehicle not found), `429`.
- **Database, Cache & Event Specifications:**
  - **PostgreSQL/PostGIS:** `vehicles` (`home_base_point`, `status`), `booking_requests` (`pickup_point` via `idx_booking_requests_pickup_geo`).
  - **Redis Keys:** `veh:{vehicleId}:loc` (read latest live coordinates).

---

### `US-M07-03` — Partner ERP Programmatic Load Board Query
- **Story ID:** `US-M07-03`
- **Title & Priority:** Partner ERP Programmatic Load Board Query (`P2`) | **Story Points:** `3` | **Target Portal/App:** Partner REST API (`PARTNER_API`)
- **User Story:** As a `PARTNER_API` integrator, I want to query active marketplace listings programmatically using a scoped API key, so that our corporate ERP can automate carrier discovery.
- **Acceptance Criteria:**
  - **Given** a valid `PARTNER_API` client with a scoped HMAC/API key,
  - **When** the ERP calls `GET /api/v1/listings/search` with pickup coordinates and `qty_kg`,
  - **Then** Traefik enforces rate limits and TLS, Core Service validates the `PARTNER_API` role, and returns `200 OK` with matching `ACTIVE` listings and OSRM distance/duration.
- **Step-by-Step User & System Flow:**
  1. Partner ERP sends an HTTPS `GET /api/v1/listings/search?lat=...&lng=...&qty_kg=...` request signed with its scoped HMAC/API key headers.
  2. Traefik terminates TLS and applies per-tenant rate limiting (`429` if exceeded).
  3. Core Service security filter authenticates the API key against `user_roles` (`role = 'PARTNER_API'`), verifying tenant scope and active status.
  4. `SearchListingsUseCase` executes the PostGIS `ST_DWithin` + `remaining_kg >= qty_kg` query (with Redis caching) and optional OSRM route calculation, returning `200 OK` JSON.
- **UI/UX & Client Validation Rules:**
  - **Target:** Headless Partner REST API (no interactive browser UI; API key management & usage metrics visible in Business/Admin portals).
- **API Contract & Error Handling:**
  - **Endpoint:** `GET /api/v1/listings/search` | **Auth/Roles:** Scoped HMAC/API Key, `PARTNER_API`
  - **Response (`200 OK`):** Standard `ListingSearchResponse` JSON with `items`, `distanceKm`, `durationMin`, and pagination metadata.
  - **Error Responses (`{ "code", "message", "traceId" }`):** `400` (invalid coordinates/`qty_kg`), `401` (invalid/expired API key or HMAC signature), `403` (missing `PARTNER_API` role/scope), `429` (Traefik rate limit exceeded).
- **Database, Cache & Event Specifications:**
  - **PostgreSQL/PostGIS:** `user_roles` (`role = 'PARTNER_API'`), `listings` (`idx_listings_geo_active`).
  - **Redis Keys:** `search:listings:{filterHash}` and Traefik/Redis rate-limit counters.

---

## Module M08: Booking Requests & Owner Decision (`M08-Request`)

### `US-M08-01` — Submit Booking Request with Optional B2B Approval Gate
- **Story ID:** `US-M08-01`
- **Title & Priority:** Submit Booking Request with Optional B2B Approval Gate (`P0 - MVP`) | **Story Points:** `5` | **Target Portal/App:** Customer Portal (`/customer`), Business Portal (`/business`), Customer App
- **User Story:** As a `CUSTOMER` or `BIZ_BOOKER`, I want to submit a booking request (`INSTANT`, `SCHEDULED`, or `RECURRING`) for an active listing, with automatic routing to a `BIZ_APPROVER` when corporate spend limits are exceeded, so that bookings follow personal or corporate governance.
- **Acceptance Criteria:**
  - **Given** an `ACTIVE` listing with `remaining_kg >= qty_kg` and `remaining_m3 >= qty_m3`,
  - **When** a `CUSTOMER` or `BIZ_BOOKER` submits `POST /api/v1/listings/{id}/requests` with `Idempotency-Key`, `qty_kg`, `qty_m3`, `offered_price`, `pickup_point`, and `booking_mode`,
  - **Then** for standard requests, `booking_requests` is inserted with `status = 'REQUESTED'` and `response_deadline = now + CFG01`, Quartz schedules `ResponseWindowExpiryJob` (`JOB-03`), `RequestCreatedEvent` (`EVT-09`) is published to Kafka, and `201 Created` is returned.
  - **Given** a `BIZ_BOOKER` submits a request whose amount exceeds the company limit,
  - **When** the request is created,
  - **Then** `booking_requests.status` is set to `'PENDING_APPROVAL'` until a `BIZ_APPROVER` approves it, transitioning it to `'REQUESTED'` and scheduling `JOB-03`.
- **Step-by-Step User & System Flow:**
  1. `CUSTOMER` or `BIZ_BOOKER` clicks **Request Booking** on a listing card, selects `booking_mode` (`INSTANT`, `SCHEDULED`, `RECURRING`), enters `qty_kg`, `qty_m3`, `offered_price`, and pins `pickup_point`.
  2. Client validates inputs, generates `Idempotency-Key`, disables the submit button, and calls `POST /api/v1/listings/{id}/requests`.
  3. Core Service verifies `Idempotency-Key` in Redis, loads `listings` (`status = 'ACTIVE'`), and checks `remaining_kg >= qty_kg` and `remaining_m3 >= qty_m3` (`422` if insufficient capacity or `409` if listing is not `ACTIVE`).
  4. If the caller is a `BIZ_BOOKER` and `offered_price` exceeds the company approval threshold, Core Service inserts `booking_requests` with `status = 'PENDING_APPROVAL'` and `company_id`; otherwise inserts with `status = 'REQUESTED'` and `response_deadline = NOW() + CFG01`.
  5. For `REQUESTED` requests, Quartz schedules `ResponseWindowExpiryJob` (`JOB-03`) at `response_deadline`, and Core Service publishes `RequestCreatedEvent` (`EVT-09`) to Kafka.
  6. When a `BIZ_APPROVER` later approves a `PENDING_APPROVAL` request, Core Service transitions `status` to `'REQUESTED'`, sets `response_deadline = NOW() + CFG01`, schedules `JOB-03`, and publishes `EVT-09`.
  7. Core Service caches idempotency response and returns `201 Created`. UI shows `"Booking request submitted"` (or `"Sent for corporate approval"`) with a live countdown once in `REQUESTED`.
- **UI/UX & Client Validation Rules:**
  - **Route:** `/customer/listings/{id}/book`, `/business/listings/{id}/book` | Customer App -> **Book Vehicle**.
  - **Controls:** `booking_mode` selector (`INSTANT`, `SCHEDULED`, `RECURRING`), `qty_kg` (`1..remaining_kg`), `qty_m3` (`> 0..remaining_m3`), `offered_price` (`>= 0`), OSM `pickup_point` map picker.
  - **Inline Validation:** `"Requested weight exceeds available capacity"`, `"Offered price must be 0 or greater"`, `"Please select a pickup point"`.
  - **Countdown UI:** For `REQUESTED`, display `"Awaiting owner response (expires in MM:SS)"`; for `PENDING_APPROVAL`, display `"Awaiting Business Approver"`.
- **API Contract & Error Handling:**
  - **Endpoint:** `POST /api/v1/listings/{id}/requests` | **Auth/Roles:** Bearer JWT, `CUSTOMER`, `BIZ_*` | **Headers:** `Idempotency-Key: <uuid>` (required)
  - **Request Payload:** `{ "requestType": "BOOKING|RETURN_PICKUP", "bookingMode": "INSTANT|SCHEDULED|RECURRING", "qtyKg": 2500, "qtyM3": 12.50, "offeredPrice": 18500.00, "pickupPoint": { "lat": 19.0760, "lng": 72.8777 } }`
  - **Response (`201 Created`):** `{ "requestId": "uuid", "listingId": "uuid", "status": "REQUESTED|PENDING_APPROVAL", "responseDeadline": "ISO-8601", "version": 0 }`
  - **Error Responses (`{ "code", "message", "traceId" }`):** `400` (validation error), `401`, `403`, `404` (listing not found), `409` (listing not `ACTIVE`), `422` (insufficient `remaining_kg`/`remaining_m3`), `429`.
- **Database, Cache & Event Specifications:**
  - **PostgreSQL/PostGIS Tables:** `booking_requests` (`listing_id`, `customer_id`, `company_id`, `request_type`, `booking_mode`, `pickup_point GEOGRAPHY(Point,4326)`, `qty_kg > 0`, `qty_m3 > 0`, `offered_price >= 0`, `status`, `hold_used DEFAULT FALSE`, `response_deadline`, `version` `@Version`), `listings`.
  - **Quartz Job:** `JOB-03` (`ResponseWindowExpiryJob`).
  - **Kafka Events:** `EVT-09` (`RequestCreatedEvent`).
  - **Redis Keys:** `idem:requests:create:{customerId}:{idempotencyKey}` (TTL `24h`).

---

### `US-M08-02` — Owner Places Request on 30-Minute Hold ("Will Be Back Soon")
- **Story ID:** `US-M08-02`
- **Title & Priority:** Owner Places Request on 30-Minute Hold ("Will Be Back Soon") (`P0 - MVP`) | **Story Points:** `5` | **Target Portal/App:** Vehicle Owner Portal (`/owner`), Owner App
- **User Story:** As a `OWNER`, I want to place a booking request on a one-time 30-minute hold ("Will Be Back Soon"), so that I have time to confirm driver/vehicle readiness without losing the customer request.
- **Acceptance Criteria:**
  - **Given** a booking request in `status = 'REQUESTED'` with `hold_used = FALSE`,
  - **When** the `OWNER` calls `POST /api/v1/requests/{id}/hold`,
  - **Then** `booking_requests` is updated to `status = 'ON_HOLD'`, `hold_used = TRUE`, `hold_expires_at = NOW() + INTERVAL '30 minutes'`,
  - **And** Quartz cancels `JOB-03` (`ResponseWindowExpiryJob`) and schedules `HoldReminderJob` (`JOB-01`) and `HoldExpiryJob` (`JOB-02`), returning `200 OK`.
  - **Given** a request where `hold_used = TRUE` or `status != 'REQUESTED'`,
  - **When** the owner calls `POST /api/v1/requests/{id}/hold`,
  - **Then** the API returns `409 Conflict` with error code `ERR-REQ-HOLD_USED` or `ERR-REQ-INVALID_STATE`.
- **Step-by-Step User & System Flow:**
  1. `OWNER` views an incoming `REQUESTED` booking request on `/owner/requests` (or Owner App) and clicks **"Hold 30m (Will Be Back Soon)"**.
  2. Client disables the **Hold** button and calls `POST /api/v1/requests/{id}/hold`.
  3. `BookingRequestController` invokes `HoldRequestUseCase` inside `@Transactional`.
  4. Core Service verifies `OWNER` owns the target `listings.owner_id`, checks `status == 'REQUESTED'` (`409 ERR-REQ-INVALID_STATE` otherwise) and `hold_used == FALSE` (`409 ERR-REQ-HOLD_USED` otherwise).
  5. Core Service updates `booking_requests`: `status = 'ON_HOLD'`, `hold_used = TRUE`, `hold_expires_at = NOW() + INTERVAL '30 minutes'` (incrementing `@Version`).
  6. Quartz cancels `JOB-03` (`ResponseWindowExpiryJob`) and schedules `HoldReminderJob` (`JOB-01`) and `HoldExpiryJob` (`JOB-02`).
  7. Core Service returns `200 OK` with `holdExpiresAt`. UI replaces the **Hold** button with a disabled `"Hold Used"` badge and starts a 30-minute countdown timer (`MM:SS`).
- **UI/UX & Client Validation Rules:**
  - **Route:** `/owner/requests` and `/owner/requests/{id}` | Owner App -> **Incoming Requests**.
  - **Controls:** **Hold 30m ("Will Be Back Soon")** button; hidden or disabled once `hold_used = TRUE` or `status != 'REQUESTED'`.
  - **Countdown UI:** Live `30:00` countdown (`"Hold expires in MM:SS"`) computed from `hold_expires_at`.
  - **Error Display:** `409` (`ERR-REQ-HOLD_USED`) displays `"You have already used the 30-minute hold for this request."` Never show raw codes or `traceId`.
- **API Contract & Error Handling:**
  - **Endpoint:** `POST /api/v1/requests/{id}/hold` | **Auth/Roles:** Bearer JWT, `OWNER`
  - **Request Payload:** Empty `{}` (or optional reason).
  - **Response (`200 OK`):** `{ "requestId": "uuid", "status": "ON_HOLD", "holdUsed": true, "holdExpiresAt": "ISO-8601", "version": 1 }`
  - **Error Responses (`{ "code", "message", "traceId" }`):** `401`, `403` (not listing owner), `404` (request not found), `409` (`ERR-REQ-HOLD_USED`, `ERR-REQ-INVALID_STATE`, or `@Version` conflict), `429`.
- **Database, Cache & Event Specifications:**
  - **PostgreSQL Tables:** `booking_requests` (`status`, `hold_used`, `hold_expires_at`, `version` `@Version`).
  - **Quartz Jobs:** Cancels `JOB-03` (`ResponseWindowExpiryJob`); schedules `JOB-01` (`HoldReminderJob`) and `JOB-02` (`HoldExpiryJob`).

---

### `US-M08-03` — Atomic Request Acceptance with Double-Booking Prevention
- **Story ID:** `US-M08-03`
- **Title & Priority:** Atomic Request Acceptance with Double-Booking Prevention (`P0 - MVP`) | **Story Points:** `8` | **Target Portal/App:** Vehicle Owner Portal (`/owner`), Owner App
- **User Story:** As a `OWNER`, I want to accept a booking request and assign a driver atomically, so that my vehicle is never double-booked even if two requests are accepted concurrently.
  - **Acceptance Criteria:**
  - **Given** a booking request in `status IN ('REQUESTED', 'ON_HOLD')` and an `ACTIVE` linked Driver whose KYC is `APPROVED` (not `SUSPENDED` or `EXPIRED`) with non-expired DL, and a vehicle whose 5 compliance documents (`RC`, `INSURANCE`, `PERMIT`, `FITNESS`, `PUC`) are `APPROVED` and non-expired,
  - **When** the `OWNER` calls `POST /api/v1/requests/{id}/accept` with `Idempotency-Key` and `{driverId}`,
  - **Then** inside a `@Transactional` block, `AcceptRequestUseCase` locks `booking_requests`, `listings`, and `vehicles` (`SELECT ... FOR UPDATE` + JPA `@Version`), **rechecks all statuses before every critical mutation**,
  - **And** if valid: updates `booking_requests.status = 'ACCEPTED'`; for **`FTL`**, sets `listings.remaining_kg = 0`, `listings.status = 'BOOKED'` (**hidden from Customer search**), `vehicles.status = 'BOOKED'` (**blocking `UNAVAILABLE` transition**), and auto-declines competing requests to `AUTO_DECLINED`; for **`PTL`**, decrements `remaining_kg` and keeps `ACTIVE` if `> 0` (if the Owner subsequently toggles `Unavailable`, new bookings are paused via `PAUSED` while existing accepted shipments continue to completion); inserts `shipments` and `trips` (`status = 'DRIVER_ASSIGNED'`, `pickup_otp_hash`, `delivery_otp_hash`); cancels Quartz `JOB-01/02/03` and schedules `DriverAssignmentAckTimeoutJob` (`JOB-20`); publishes `EVT-11` (`RequestAcceptedEvent`) and `EVT-16` (`TripCreatedEvent`); returns `200 OK` with `tripId`.
  - **Given** a concurrent modification or insufficient `remaining_kg`,
  - **When** the transaction flushes,
  - **Then** it rolls back and returns `409 Conflict` (`OptimisticLockingFailureException` / `ERR-REQ-INVALID_STATE`).
- **Step-by-Step User & System Flow:**
  1. `OWNER` selects a verified driver from the linked drivers dropdown on `/owner/requests/{id}` and clicks **Accept & Assign Driver**.
  2. Client validates `driverId` is selected, generates `Idempotency-Key`, disables action buttons, and sends `POST /api/v1/requests/{id}/accept`.
  3. `AcceptRequestUseCase` checks Redis idempotency cache, then begins a `@Transactional` PostgreSQL transaction.
  4. Executes `SELECT * FROM booking_requests WHERE id = :requestId FOR UPDATE` and `SELECT * FROM listings WHERE id = :listingId FOR UPDATE` (JPA `@Version` checked on flush).
  5. Validates `booking_requests.status IN ('REQUESTED', 'ON_HOLD')`, `listings.status = 'ACTIVE'`, `listings.remaining_kg >= request.qty_kg`, and active `vehicle_driver_links` for `driverId`.
  6. Updates `booking_requests.status = 'ACCEPTED'`. If `load_type == 'FTL'`, sets `listings.remaining_kg = 0`, `listings.remaining_m3 = 0`, `listings.status = 'BOOKED'`, `vehicles.status = 'BOOKED'`, and bulk-updates competing `REQUESTED`/`ON_HOLD` requests on that listing to `AUTO_DECLINED`. If `PTL`, decrements `remaining_kg` and `remaining_m3` (marking `BOOKED` only if `remaining_kg == 0`).
  7. Inserts `shipments` (`status = 'CREATED'`) and `trips` (`leg_no = 1`, `status = 'DRIVER_ASSIGNED'`, `pickup_otp_hash`, `delivery_otp_hash`), plus initial `trip_events` audit row and `geofences` (`PICKUP` & `DROP`, `radius_m = 200`).
  8. On commit, Quartz cancels `JOB-01`/`JOB-02`/`JOB-03` and schedules `DriverAssignmentAckTimeoutJob` (`JOB-20`); Core Service publishes `EVT-11` (`RequestAcceptedEvent`) and `EVT-16` (`TripCreatedEvent`) to Kafka and returns `200 OK` with `tripId`.
  9. On concurrent lock/version failure, transaction rolls back and returns `409 Conflict`. UI shows `"Booking accepted! Driver assigned."` or `"This listing was just updated by another action. Please refresh."`
- **UI/UX & Client Validation Rules:**
  - **Route:** `/owner/requests/{id}` | Owner App -> **Request Detail**.
  - **Controls:** Driver dropdown (only `VERIFIED` drivers linked via `vehicle_driver_links`), **Accept & Assign Driver** primary button.
  - **Validation:** `"Please assign a verified driver before accepting."`
  - **Loading & Conflict Handling:** Disable Accept/Hold/Reject during request; on `409`, show clean conflict prompt and refresh request state.
- **API Contract & Error Handling:**
  - **Endpoint:** `POST /api/v1/requests/{id}/accept` | **Auth/Roles:** Bearer JWT, `OWNER` | **Headers:** `Idempotency-Key: <uuid>` (required)
  - **Request Payload:** `{ "driverId": "uuid" }`
  - **Response (`200 OK`):** `{ "requestId": "uuid", "shipmentId": "uuid", "tripId": "uuid", "tripStatus": "DRIVER_ASSIGNED", "listingStatus": "BOOKED|ACTIVE" }`
  - **Error Responses (`{ "code", "message", "traceId" }`):** `400`, `401`, `403`, `404`, `409` (`ERR-REQ-INVALID_STATE` or `OptimisticLockingFailureException`), `422` (unverified/unlinked driver), `429`.
- **Database, Cache & Event Specifications:**
  - **PostgreSQL Tables & Locks:** `booking_requests` (`SELECT ... FOR UPDATE`, `@Version`), `listings` (`SELECT ... FOR UPDATE`, `@Version`), `vehicles` (`@Version`), `shipments`, `trips` (`pickup_otp_hash`, `delivery_otp_hash`, `status = 'DRIVER_ASSIGNED'`), `trip_events`, `geofences` (`radius_m = 200`).
  - **Quartz Jobs:** Cancels `JOB-01`, `JOB-02`, `JOB-03`; schedules `JOB-20` (`DriverAssignmentAckTimeoutJob`).
  - **Kafka Events:** Publishes `EVT-11` (`RequestAcceptedEvent`) & `EVT-16` (`TripCreatedEvent`).
  - **Redis Keys:** `idem:requests:accept:{ownerId}:{idempotencyKey}` (TTL `24h`), invalidates `search:listings:*`.

---

### `US-M08-04` — Owner Rejects Request & Quartz Auto-Expires Unanswered Requests
- **Story ID:** `US-M08-04`
- **Title & Priority:** Owner Rejects Request & Quartz Auto-Expires Unanswered Requests (`P1`) | **Story Points:** `3` | **Target Portal/App:** Vehicle Owner Portal (`/owner`), Customer Portal (`/customer`), Core Service
- **User Story:** As a `OWNER` or `CUSTOMER`, I want unanswered requests to expire automatically and owners to be able to explicitly reject or counter-offer requests, so that customers are never left waiting indefinitely.
- **Acceptance Criteria:**
  - **Given** a booking request in `REQUESTED` or `ON_HOLD` status,
  - **When** the `OWNER` explicitly rejects the request,
  - **Then** `booking_requests.status` transitions to `REJECTED`, Quartz `JOB-01/02/03` are cancelled, and the customer is notified.
  - **Given** `response_deadline` expires while `status = 'REQUESTED'` (or `hold_expires_at` expires while `status = 'ON_HOLD'`),
  - **When** Quartz executes `ResponseWindowExpiryJob` (`JOB-03`) or `HoldExpiryJob` (`JOB-02`),
  - **Then** `booking_requests.status` transitions to `EXPIRED`.
- **Step-by-Step User & System Flow:**
  1. **Manual Rejection:** `OWNER` opens `/owner/requests/{id}`, clicks **Reject Request**, optionally selects/enters a rejection reason, and confirms.
  2. Client calls `POST /api/v1/requests/{id}/reject`. Core Service verifies `OWNER` ownership and `status IN ('REQUESTED', 'ON_HOLD')` (`409 ERR-REQ-INVALID_STATE` otherwise).
  3. Core Service updates `booking_requests.status = 'REJECTED'` (incrementing `@Version`), cancels Quartz `JOB-01`, `JOB-02`, and `JOB-03`, publishes rejection notification event to Kafka, and returns `200 OK`.
  4. **Automated Expiry:** If the owner does not act, Quartz triggers `ResponseWindowExpiryJob` (`JOB-03`) at `response_deadline` (for `REQUESTED`) or `HoldExpiryJob` (`JOB-02`) at `hold_expires_at` (for `ON_HOLD`).
  5. The job transitions `booking_requests.status` to `'EXPIRED'` (only if still in `REQUESTED`/`ON_HOLD`) and notifies the customer.
  6. Customer Portal (`/customer/requests`) updates the request badge to `REJECTED` or `EXPIRED` with a prompt to search for another vehicle.
- **UI/UX & Client Validation Rules:**
  - **Routes:** `/owner/requests/{id}`, `/customer/requests` | Owner/Customer Apps.
  - **Controls:** **Reject** button with confirmation modal; optional reason input.
  - **Display:** `REJECTED` (red badge) and `EXPIRED` (gray badge) are terminal states; action buttons are hidden.
- **API Contract & Error Handling:**
  - **Endpoint:** `POST /api/v1/requests/{id}/reject` | **Auth/Roles:** Bearer JWT, `OWNER`
  - **Request Payload:** `{ "reason": "string (optional)" }`
  - **Response (`200 OK`):** `{ "requestId": "uuid", "status": "REJECTED", "version": 2 }`
  - **Error Responses (`{ "code", "message", "traceId" }`):** `400`, `401`, `403`, `404`, `409` (`ERR-REQ-INVALID_STATE` or `@Version` conflict), `429`.
- **Database, Cache & Event Specifications:**
  - **PostgreSQL Tables:** `booking_requests` (`status` -> `'REJECTED'` | `'EXPIRED'`, `version` `@Version`).
  - **Quartz Jobs:** Cancels `JOB-01`, `JOB-02`, `JOB-03` on reject; executes `JOB-03` (`ResponseWindowExpiryJob`) and `JOB-02` (`HoldExpiryJob`) for expiry.
  - **Kafka Events:** Publishes request rejection/expiry notification event for `M13-Notifications`.

---

## Module M09: Return-Load Marketplace (`M09-ReturnLoad`)

### `US-M09-01` — Transition Vehicle to `AVAILABLE_FOR_RETURN_LOAD` & Prompt Owner
- **Story ID:** `US-M09-01`
- **Title & Priority:** Transition Vehicle to `AVAILABLE_FOR_RETURN_LOAD` & Prompt Owner (`P0 - MVP`) | **Story Points:** `3` | **Target Portal/App:** Vehicle Owner Portal (`/owner`), Owner App, Notification Service
- **User Story:** As a `OWNER`, I want my vehicle to automatically enter `AVAILABLE_FOR_RETURN_LOAD` upon delivery and receive a prompt asking if I want a return load from the drop location, so that I can immediately book a backhaul trip.
- **Acceptance Criteria:**
  - **Given** a trip transitions to `trips.status = 'DELIVERED'` upon Delivery OTP + POD verification,
  - **When** `TripDeliveredEvent` (`EVT-20`) is emitted,
  - **Then** `vehicles.status` is updated to `'AVAILABLE_FOR_RETURN_LOAD'`,
  - **And** the Owner receives a push/portal prompt: "Publish Return Load from Drop Location?" pre-filled with the trip's drop coordinates and vehicle capacity.
- **Step-by-Step User & System Flow:**
  1. Driver completes Delivery OTP + POD (`POST /api/v1/trips/{tripId}/pod` in `US-M10-03`).
  2. Inside the same transaction, `SubmitPodUseCase` updates `trips.status = 'DELIVERED'` and `vehicles.status = 'AVAILABLE_FOR_RETURN_LOAD'`.
  3. Core Service publishes `TripDeliveredEvent` (`EVT-20`) to Kafka with `tripId`, `vehicleId`, `ownerId`, and drop coordinates (`pod_location` / `DROP` geofence).
  4. `M13-Notifications` consumes `EVT-20` and sends a push notification + portal alert to the `OWNER`: `"Trip delivered! Publish Return Load from Drop Location?"` with deep-link to `/owner/trips/{tripId}/return-load`.
  5. When the `OWNER` opens the prompt in `/owner` or Owner App, the form is pre-filled with the trip's drop coordinates, vehicle `capacity_kg`, and `capacity_m3`.
- **UI/UX & Client Validation Rules:**
  - **Route:** `/owner/trips/{tripId}/return-load` (or modal banner on `/owner/dashboard`) | Owner App -> **Return Load Prompt**.
  - **Display:** Banner/modal highlighting vehicle registration, drop city/coordinates on OSM map, and **Yes, Publish Return Load** / **No, Mark Available** actions.
- **API Contract & Error Handling:**
  - **Trigger:** Internal event `EVT-20` (`TripDeliveredEvent`) emitted by `POST /api/v1/trips/{tripId}/pod`.
  - **Portal Fetch:** `GET /api/v1/trips/{tripId}` (Role: `OWNER`) provides drop coordinates and vehicle capacity to pre-fill the prompt.
- **Database, Cache & Event Specifications:**
  - **PostgreSQL Tables:** `trips` (`status = 'DELIVERED'`), `vehicles` (`status = 'AVAILABLE_FOR_RETURN_LOAD'`), `pods` (`pod_location`).
  - **Kafka Events:** `EVT-20` (`TripDeliveredEvent`).

---

### `US-M09-02` — Publish Pre-Filled `RETURN_LOAD` Listing at Destination
- **Story ID:** `US-M09-02`
- **Title & Priority:** Publish Pre-Filled `RETURN_LOAD` Listing at Destination (`P0 - MVP`) | **Story Points:** `5` | **Target Portal/App:** Vehicle Owner Portal (`/owner`), Owner App
- **User Story:** As a `OWNER`, I want to confirm or decline the return-load prompt with one action so that my vehicle either publishes an editable `RETURN_LOAD` listing at the drop location or returns to `AVAILABLE`.
- **Acceptance Criteria:**
  - **Given** a delivered trip whose vehicle is in `status = 'AVAILABLE_FOR_RETURN_LOAD'`,
  - **When** the `OWNER` calls `POST /api/v1/trips/{tripId}/return-load` with `{answer: "YES", price_amount}` (and optional edits to window/capacity),
  - **Then** the Core Service inserts a new row into `listings` with `listing_type = 'RETURN_LOAD'`, `source_trip_id = tripId`, `available_location` = trip drop point, `status = 'ACTIVE'`, updates `vehicles.status = 'LISTED'`, publishes `EVT-05`, and returns `201 Created`.
  - **Given** the `OWNER` calls `POST /api/v1/trips/{tripId}/return-load` with `{answer: "NO"}`,
  - **Then** `vehicles.status` transitions from `AVAILABLE_FOR_RETURN_LOAD` to `AVAILABLE` and returns `200 OK`.
- **Step-by-Step User & System Flow:**
  1. `OWNER` reviews the pre-filled Return Load form at `/owner/trips/{tripId}/return-load` (optionally adjusting `price_amount`, `price_model`, `load_type`, `capacity_kg`, `capacity_m3`, `available_from`, `available_until`).
  2. Owner clicks **Publish Return Load** (`answer: "YES"`) or **Decline / Mark Available** (`answer: "NO"`).
  3. Client disables both buttons and calls `POST /api/v1/trips/{tripId}/return-load`.
  4. `ReturnLoadController` delegates to `AnswerReturnLoadUseCase` (`com.transtrack.core.returnload`).
  5. Inside `@Transactional`, Core Service verifies `OWNER` ownership of the trip's vehicle and checks `vehicles.status == 'AVAILABLE_FOR_RETURN_LOAD'` (`409` otherwise).
  6. If `answer == "YES"`: validates `price_amount >= 0`, inserts into `listings` (`listing_type = 'RETURN_LOAD'`, `source_trip_id = tripId`, `available_location` = trip drop point, `remaining_kg = capacity_kg`, `remaining_m3 = capacity_m3`, `status = 'ACTIVE'`), updates `vehicles.status = 'LISTED'`, invalidates Redis search cache, publishes `EVT-05` (`ListingPublishedEvent`), and returns `201 Created`.
  7. If `answer == "NO"`: updates `vehicles.status = 'AVAILABLE'` and returns `200 OK`.
- **UI/UX & Client Validation Rules:**
  - **Route:** `/owner/trips/{tripId}/return-load` | Owner App -> **Return Load Prompt**.
  - **Controls:** Editable `price_amount` (`>= 0`), `price_model`, `load_type` (`FTL`/`PTL`), `available_until` datetime picker, **Publish Return Load** (`YES`), **No, Return to Available** (`NO`).
  - **Validation:** `"Price amount is required when publishing a return load"`, `"Available until must be in the future"`.
- **API Contract & Error Handling:**
  - **Endpoint:** `POST /api/v1/trips/{tripId}/return-load` | **Auth/Roles:** Bearer JWT, `OWNER`
  - **Request Payload:** `{ "answer": "YES|NO", "loadType": "FTL|PTL", "priceModel": "PER_TRIP|PER_TON|PER_KM|PER_PACKAGE", "priceAmount": 16000.00, "capacityKg": 10000, "capacityM3": 45.50, "availableFrom": "ISO-8601", "availableUntil": "ISO-8601" }`
  - **Response:** `201 Created` `{ "listingId": "uuid", "listingType": "RETURN_LOAD", "sourceTripId": "uuid", "status": "ACTIVE", "vehicleStatus": "LISTED" }` (for `YES`) or `200 OK` `{ "vehicleId": "uuid", "vehicleStatus": "AVAILABLE" }` (for `NO`).
  - **Error Responses (`{ "code", "message", "traceId" }`):** `400`, `401`, `403`, `404` (trip not found), `409` (vehicle not in `AVAILABLE_FOR_RETURN_LOAD`), `422`, `429`.
- **Database, Cache & Event Specifications:**
  - **PostgreSQL/PostGIS Tables:** `listings` (`listing_type = 'RETURN_LOAD'`, `source_trip_id`, `available_location`, `status = 'ACTIVE'`), `vehicles` (`status` -> `'LISTED'` or `'AVAILABLE'`, `version` `@Version`).
  - **Kafka Events:** Publishes `EVT-05` (`ListingPublishedEvent`) on `YES`.
  - **Redis Keys:** Invalidates `search:listings:*` on `YES`.

---

### `US-M09-03` — Customer Books a `RETURN_LOAD` Listing
- **Story ID:** `US-M09-03`
- **Title & Priority:** Customer Books a `RETURN_LOAD` Listing (`P1`) | **Story Points:** `3` | **Target Portal/App:** Customer Portal (`/customer`), Business Portal (`/business`), Customer App
- **User Story:** As a `CUSTOMER` or `BIZ_BOOKER`, I want to discover and book `RETURN_LOAD` listings along a vehicle's return corridor, so that I can secure competitive backhaul rates while chaining the vehicle's next trip.
- **Acceptance Criteria:**
  - **Given** an `ACTIVE` listing with `listing_type = 'RETURN_LOAD'`,
  - **When** a customer searches via `GET /api/v1/listings/search` and submits `POST /api/v1/listings/{id}/requests`,
  - **Then** `booking_requests` is created with `request_type = 'RETURN_PICKUP'`, following the same Owner Hold/Accept (`SELECT ... FOR UPDATE`) and Trip execution chain.
- **Step-by-Step User & System Flow:**
  1. `CUSTOMER` or `BIZ_BOOKER` searches the Load Board (`GET /api/v1/listings/search`), seeing `RETURN_LOAD` listings highlighted with a `"Return Load"` badge.
  2. User selects a `RETURN_LOAD` listing, enters `qty_kg`, `qty_m3`, `offered_price`, `pickup_point`, and clicks **Request Return-Load Booking**.
  3. Client submits `POST /api/v1/listings/{id}/requests` with `Idempotency-Key` and `requestType = 'RETURN_PICKUP'`.
  4. Core Service validates capacity and listing status (`ACTIVE`), inserts `booking_requests` with `request_type = 'RETURN_PICKUP'` (and `PENDING_APPROVAL` or `REQUESTED`), schedules Quartz `JOB-03`, and publishes `EVT-09`.
  5. Owner processes the request using the standard Hold (`JOB-01`/`JOB-02`) and Atomic Accept (`SELECT ... FOR UPDATE` + `@Version`) flow, chaining the vehicle's next trip.
- **UI/UX & Client Validation Rules:**
  - **Routes:** `/customer/load-board`, `/business/load-board`, `/customer/listings/{id}/book` | Customer App.
  - **Visuals:** Distinct `"Return Load"` pill badge on listing cards and OSM map pins.
  - **Validation:** Same capacity, price, and pickup point validation rules as `US-M08-01`.
- **API Contract & Error Handling:**
  - **Endpoints:** `GET /api/v1/listings/search` and `POST /api/v1/listings/{id}/requests` | **Auth/Roles:** Bearer JWT, `CUSTOMER`, `BIZ_*`
  - **Request Payload:** `{ "requestType": "RETURN_PICKUP", "bookingMode": "INSTANT|SCHEDULED|RECURRING", "qtyKg": 2000, "qtyM3": 10.0, "offeredPrice": 14000.00, "pickupPoint": { "lat": 18.5204, "lng": 73.8567 } }`
  - **Response (`201 Created`):** `{ "requestId": "uuid", "listingId": "uuid", "requestType": "RETURN_PICKUP", "status": "REQUESTED|PENDING_APPROVAL", "responseDeadline": "ISO-8601" }`
  - **Error Responses (`{ "code", "message", "traceId" }`):** `400`, `401`, `403`, `404`, `409`, `422`, `429`.
- **Database, Cache & Event Specifications:**
  - **PostgreSQL/PostGIS Tables:** `listings` (`listing_type = 'RETURN_LOAD'`), `booking_requests` (`request_type = 'RETURN_PICKUP'`).
  - **Quartz & Kafka:** `JOB-03` (`ResponseWindowExpiryJob`), `EVT-09` (`RequestCreatedEvent`).

---

## Module M10: Trip Execution & POD (`M10-Trip`)

### `US-M10-01` — Driver Receives Trip Assignment & Starts En-Route to Pickup
- **Story ID:** `US-M10-01`
- **Title & Priority:** Driver Receives Trip Assignment & Starts En-Route to Pickup (`P0 - MVP`) | **Story Points:** `3` | **Target Portal/App:** Driver App (Mobile Only)
- **User Story:** As a `DRIVER` (hired or Owner-Driver), I want to view my assigned trip in the mobile-only Driver App and start heading to the pickup location, so that the customer and owner know I am en route.
- **Acceptance Criteria:**
  - **Given** a trip in `trips.status = 'DRIVER_ASSIGNED'` assigned to a driver with an active `vehicle_driver_links` record,
  - **When** the `DRIVER` acknowledges and taps "Start Trip to Pickup" before `DriverAssignmentAckTimeoutJob` (`JOB-20`) fires,
  - **Then** `trips.status` transitions to `EN_ROUTE_TO_PICKUP` and `started_at` is recorded.
  - **Given** the driver arrives within `200m` of the `PICKUP` geofence (`geofences.fence_type = 'PICKUP'`),
  - **When** the geofence entry event is processed,
  - **Then** `trips.status` transitions to `ARRIVED_AT_PICKUP`.
- **Step-by-Step User & System Flow:**
  1. `DRIVER` receives push notification for `TripCreatedEvent` (`EVT-16`) and opens the **Assigned Trip** screen in the mobile-only Driver App.
  2. Driver taps **Start Trip to Pickup** before `DriverAssignmentAckTimeoutJob` (`JOB-20`) expires.
  3. Driver App sends `POST /api/v1/trips/{tripId}/start` with current GPS coordinates.
  4. Core Service verifies `DRIVER` identity matches `trips.driver_id` and active `vehicle_driver_links`, checks `trips.status == 'DRIVER_ASSIGNED'`, updates `trips.status = 'EN_ROUTE_TO_PICKUP'` and `started_at = NOW()`, cancels `JOB-20`, appends `trip_events` (`DRIVER_ASSIGNED` -> `EN_ROUTE_TO_PICKUP`), and returns `200 OK`.
  5. Driver App begins streaming GPS pings to `M11-Tracking` (`POST /api/v1/tracking/trips/{tripId}/pings`).
  6. When `GeofenceService` detects the driver within `200m` of `geofences` (`fence_type = 'PICKUP'`), `GEOFENCE_ENTER` triggers `trips.status` transition from `EN_ROUTE_TO_PICKUP` to `ARRIVED_AT_PICKUP` and records a `trip_events` row.
- **UI/UX & Client Validation Rules:**
  - **App:** Driver App (Mobile Only) -> **Active Trip** screen.
  - **Controls:** **Start Trip to Pickup** primary action button; OSRM turn-by-turn route preview to pickup pin; live geofence distance indicator.
  - **Countdown/State:** Shows acknowledgment deadline if `JOB-20` is pending; disables **Start Trip** while request is in flight.
- **API Contract & Error Handling:**
  - **Endpoint:** `POST /api/v1/trips/{tripId}/start` | **Auth/Roles:** Bearer JWT, `DRIVER`
  - **Request Payload:** `{ "lat": 19.0760, "lng": 72.8777 }`
  - **Response (`200 OK`):** `{ "tripId": "uuid", "status": "EN_ROUTE_TO_PICKUP", "startedAt": "ISO-8601" }`
  - **Error Responses (`{ "code", "message", "traceId" }`):** `400`, `401`, `403` (not assigned driver), `404` (trip not found), `409` (trip not in `DRIVER_ASSIGNED`), `429`.
- **Database, Cache & Event Specifications:**
  - **PostgreSQL/PostGIS Tables:** `trips` (`status`, `started_at`, `driver_id`), `vehicle_driver_links`, `geofences` (`fence_type = 'PICKUP'`, `radius_m = 200`), `trip_events` (`from_status`, `to_status`, `actor_user_id`, `location`).
  - **Quartz Job:** Cancels `JOB-20` (`DriverAssignmentAckTimeoutJob`).

---

### `US-M10-02` — Driver Confirms Pickup via Geofence, 6-Digit Pickup OTP & Photos
- **Story ID:** `US-M10-02`
- **Title & Priority:** Driver Confirms Pickup via Geofence, 6-Digit Pickup OTP & Photos (`P0 - MVP`) | **Story Points:** `5` | **Target Portal/App:** Driver App (Mobile Only)
- **User Story:** As a `DRIVER`, I want to verify the customer's 6-digit Pickup OTP and upload loading/goods photos at the pickup point, so that shipment custody is securely transferred and live transit begins.
- **Acceptance Criteria:**
  - **Given** a trip in `ARRIVED_AT_PICKUP` within the 200m `PICKUP` geofence,
  - **When** the `DRIVER` submits `POST /api/v1/trips/{tripId}/pickup/confirm` with the 6-digit Pickup OTP and MinIO goods photo URLs,
  - **Then** the Core Service verifies the OTP against `trips.pickup_otp_hash`, updates `trips.status` to `PICKED_UP` -> `IN_TRANSIT`, updates `vehicles.status = 'ON_TRIP'`, publishes `EVT-19` (`PickupConfirmed`), and returns `200 OK`.
  - **Given** the driver is outside the 200m pickup geofence or enters an invalid OTP,
  - **When** calling `POST /api/v1/trips/{tripId}/pickup/confirm`,
  - **Then** the API rejects with `400 Bad Request` or `409 Conflict` (`ERR-TRP-NOT_IN_GEOFENCE` or `ERR-TRP-OTP_INVALID`).
- **Step-by-Step User & System Flow:**
  1. Once `trips.status = 'ARRIVED_AT_PICKUP'`, the Driver App enables the **Confirm Pickup** flow.
  2. Driver captures loading/goods photos, uploads them to the MinIO private bucket via pre-signed upload URL, and enters the 6-digit Pickup OTP provided by the customer/consignor.
  3. Driver App disables the submit button and sends `POST /api/v1/trips/{tripId}/pickup/confirm` with `pickupOtp`, `photoUrls`, and current GPS `lat`/`lng`.
  4. `ConfirmPickupUseCase` (`com.transtrack.core.trip`) verifies the `DRIVER` is assigned to `tripId` and `trips.status == 'ARRIVED_AT_PICKUP'`.
  5. Core Service checks PostGIS distance against the trip's `PICKUP` geofence (`<= 200m`); if outside, rejects with `409 Conflict` (`ERR-TRP-NOT_IN_GEOFENCE`).
  6. Core Service hashes the submitted OTP and compares in constant time against `trips.pickup_otp_hash`; if mismatch, rejects with `400 Bad Request` (`ERR-TRP-OTP_INVALID`).
  7. Inside `@Transactional`, Core Service transitions `trips.status` (`ARRIVED_AT_PICKUP` -> `PICKED_UP` -> `IN_TRANSIT`), updates `shipments.status = 'IN_PROGRESS'` and `vehicles.status = 'ON_TRIP'`, appends `trip_events` rows (storing photo metadata), publishes `EVT-19` (`PickupConfirmed`) to Kafka, and returns `200 OK`.
- **UI/UX & Client Validation Rules:**
  - **App:** Driver App (Mobile Only) -> **Pickup Confirmation**.
  - **Controls:** 6 individual numeric OTP digit boxes, camera/photo upload strip (MinIO), **Confirm Pickup** button.
  - **Inline Validation:** `"Enter all 6 OTP digits"`, `"Upload at least one loading photo"`.
  - **Error Display:** `ERR-TRP-NOT_IN_GEOFENCE` maps to `"Move within 200m of the pickup point to confirm pickup."`; `ERR-TRP-OTP_INVALID` maps to `"Invalid Pickup OTP. Please check with the sender and try again."`
- **API Contract & Error Handling:**
  - **Endpoint:** `POST /api/v1/trips/{tripId}/pickup/confirm` | **Auth/Roles:** Bearer JWT, `DRIVER`
  - **Request Payload:** `{ "pickupOtp": "123456", "photoUrls": ["minio://..."], "lat": 19.0760, "lng": 72.8777 }`
  - **Response (`200 OK`):** `{ "tripId": "uuid", "status": "IN_TRANSIT", "vehicleStatus": "ON_TRIP" }`
  - **Error Responses (`{ "code", "message", "traceId" }`):** `400` (`ERR-TRP-OTP_INVALID` or validation error), `401`, `403`, `404`, `409` (`ERR-TRP-NOT_IN_GEOFENCE` or invalid trip status), `429`.
- **Database, Cache & Event Specifications:**
  - **PostgreSQL/PostGIS & Storage:** `trips` (`pickup_otp_hash`, `status`), `shipments` (`status = 'IN_PROGRESS'`), `vehicles` (`status = 'ON_TRIP'`), `geofences` (`PICKUP`, `radius_m = 200`), `trip_events`, MinIO private bucket for goods photos.
  - **Kafka Events:** Publishes `EVT-19` (`PickupConfirmed`).

---

### `US-M10-03` — Driver Captures Delivery OTP & Proof of Delivery (POD)
- **Story ID:** `US-M10-03`
- **Title & Priority:** Driver Captures Delivery OTP & Proof of Delivery (POD) (`P0 - MVP`) | **Story Points:** `5` | **Target Portal/App:** Driver App (Mobile Only)
- **User Story:** As a `DRIVER`, I want to verify the consignee's Delivery OTP and capture digital signature, remarks, and GPS-tagged POD at the drop location, so that delivery is proven and escrow can be released.
- **Acceptance Criteria:**
  - **Given** a trip in `ARRIVED_AT_DROP` (within 200m `DROP` geofence),
  - **When** the `DRIVER` submits `POST /api/v1/trips/{tripId}/pod` with `{deliveryOtp, receiverName, signatureUrl, remarks, pod_location}` (where `remarks` is `OK | DAMAGED | SHORT | WET | TAMPERED` and `signatureUrl` points to MinIO),
  - **Then** the Core Service verifies `delivery_otp_hash`, inserts a record into `pods`, updates `trips.status = 'DELIVERED'` (`delivered_at = NOW()`), updates `vehicles.status = 'AVAILABLE_FOR_RETURN_LOAD'`, publishes `TripDeliveredEvent` (`EVT-20`), and returns `200 OK`.
  - **Given** an invalid Delivery OTP,
  - **When** submitting `POST /api/v1/trips/{tripId}/pod`,
  - **Then** the API returns `400 Bad Request` with `ERR-TRP-OTP_INVALID`.
- **Step-by-Step User & System Flow:**
  1. Upon arrival within `200m` of the `DROP` geofence, `trips.status` transitions to `ARRIVED_AT_DROP`, enabling **Capture POD** in the Driver App.
  2. Driver collects the consignee's `receiverName`, captures digital signature on canvas (uploaded to MinIO -> `signatureUrl`), selects `remarks` (`OK`, `DAMAGED`, `SHORT`, `WET`, `TAMPERED`), and enters the 6-digit Delivery OTP.
  3. Driver App disables the submit button and sends `POST /api/v1/trips/{tripId}/pod` with `pod_location`.
  4. `SubmitPodUseCase` (`com.transtrack.core.trip`) verifies `DRIVER` assignment, `trips.status == 'ARRIVED_AT_DROP'`, and `DROP` geofence proximity (`<= 200m`, `409 ERR-TRP-NOT_IN_GEOFENCE` if outside).
  5. Core Service verifies `deliveryOtp` against `trips.delivery_otp_hash` (`400 ERR-TRP-OTP_INVALID` on mismatch).
  6. Inside `@Transactional`, Core Service inserts into `pods` (`trip_id` `UNIQUE`, `receiver_name`, `signature_url`, `remarks`, `pod_location`, `captured_at`), updates `trips.status = 'DELIVERED'` and `delivered_at = NOW()`, updates `shipments.status = 'DELIVERED'`, updates `vehicles.status = 'AVAILABLE_FOR_RETURN_LOAD'`, and appends `trip_events`.
  7. Core Service publishes `TripDeliveredEvent` (`EVT-20`) to Kafka and returns `200 OK`. Driver App shows `"Delivery confirmed & POD saved."`
- **UI/UX & Client Validation Rules:**
  - **App:** Driver App (Mobile Only) -> **Proof of Delivery (POD)**.
  - **Controls:** 6-digit Delivery OTP input, `receiverName` text field (`max 120` chars), signature pad canvas, `remarks` radio/dropdown (`OK`, `DAMAGED`, `SHORT`, `WET`, `TAMPERED`), **Submit POD** button.
  - **Inline Validation:** `"Receiver name is required"`, `"Capture consignee signature"`, `"Enter 6-digit Delivery OTP"`.
  - **Error Display:** `ERR-TRP-OTP_INVALID` shows `"Invalid Delivery OTP. Please verify with the consignee."`
- **API Contract & Error Handling:**
  - **Endpoint:** `POST /api/v1/trips/{tripId}/pod` | **Auth/Roles:** Bearer JWT, `DRIVER`
  - **Request Payload:** `{ "deliveryOtp": "654321", "receiverName": "Ramesh Kumar", "signatureUrl": "minio://pods/sig.png", "remarks": "OK|DAMAGED|SHORT|WET|TAMPERED", "podLocation": { "lat": 18.5204, "lng": 73.8567 } }`
  - **Response (`200 OK`):** `{ "tripId": "uuid", "podId": "uuid", "status": "DELIVERED", "deliveredAt": "ISO-8601", "vehicleStatus": "AVAILABLE_FOR_RETURN_LOAD" }`
  - **Error Responses (`{ "code", "message", "traceId" }`):** `400` (`ERR-TRP-OTP_INVALID`), `401`, `403`, `404`, `409` (`ERR-TRP-NOT_IN_GEOFENCE`, duplicate POD, or invalid trip status), `429`.
- **Database, Cache & Event Specifications:**
  - **PostgreSQL/PostGIS & Storage:** `pods` (`id`, `trip_id UNIQUE`, `receiver_name`, `signature_url`, `remarks CHECK (...)`, `pod_location GEOGRAPHY(Point,4326)`, `captured_at`), `trips` (`status = 'DELIVERED'`, `delivered_at`), `shipments`, `vehicles` (`status = 'AVAILABLE_FOR_RETURN_LOAD'`), `trip_events`, MinIO private bucket.
  - **Kafka Events:** Publishes `EVT-20` (`TripDeliveredEvent`).

---

### `US-M10-04` — View Digital LR/POD Verification & Trip Completion
- **Story ID:** `US-M10-04`
- **Title & Priority:** View Digital LR/POD Verification & Trip Completion (`P1`) | **Story Points:** `3` | **Target Portal/App:** Customer Portal (`/customer`), Business Portal (`/business`), Public Pages (`/verify/{code}`)
- **User Story:** As a `CUSTOMER` or `PUBLIC` consignee, I want to view the verified digital POD/LR and see the trip transition to `COMPLETED` once escrow settles, so that I have auditable proof of delivery.
- **Acceptance Criteria:**
  - **Given** a trip in `DELIVERED` status with a recorded `pods` row,
  - **When** escrow settlement completes,
  - **Then** `trips.status` transitions from `DELIVERED` to `COMPLETED` and `shipments.status` updates accordingly.
  - **And** a user opening `/verify/{code}` (Thymeleaf SSR) or viewing the trip in `/customer` or `/business` can inspect the POD `receiver_name`, `remarks`, `captured_at`, and MinIO pre-signed `signature_url`.
- **Step-by-Step User & System Flow:**
  1. When `M14-Payments` completes escrow settlement for a `DELIVERED` trip (with no blocking claim), Core Service transitions `trips.status` from `DELIVERED` to `COMPLETED` and `shipments.status` to `COMPLETED`, recording a `trip_events` audit entry.
  2. A `CUSTOMER` or `BIZ_*` user opens `/customer/trips/{tripId}` (or `/business/trips/{tripId}`), or a `PUBLIC` consignee opens `/verify/{code}` (Spring Boot Thymeleaf SSR).
  3. Backend validates access (authenticated owner/customer or valid verification `code`), queries `trips`, `shipments`, `pods`, and `trip_events`.
  4. Backend generates a short-lived MinIO pre-signed GET URL for `pods.signature_url` (never exposing raw internal MinIO credentials).
  5. UI renders the digital LR/POD card showing `receiver_name`, `remarks`, `captured_at`, trip timeline, and the signature image.
- **UI/UX & Client Validation Rules:**
  - **Routes:** `/verify/{code}` (Thymeleaf SSR, Public), `/customer/trips/{tripId}`, `/business/trips/{tripId}` (React).
  - **Display:** Read-only verification badge (`DELIVERED` / `COMPLETED`), condition badge (`OK` green, `DAMAGED`/`SHORT`/`WET`/`TAMPERED` amber/red), formatted local timestamp, and signature preview.
  - **Error State:** Invalid/unknown `/verify/{code}` renders a clean `"Verification record not found or expired"` page.
- **API Contract & Error Handling:**
  - **Endpoints:** `GET /verify/{code}` (Public SSR) | `GET /api/v1/trips/{tripId}/pod` (Bearer JWT, `CUSTOMER`, `BIZ_*`, `OWNER`, `ADMIN_*`)
  - **Response (`200 OK`):** `{ "tripId": "uuid", "tripStatus": "DELIVERED|COMPLETED", "receiverName": "Ramesh Kumar", "remarks": "OK", "capturedAt": "ISO-8601", "signaturePresignedUrl": "https://..." }`
  - **Error Responses (`{ "code", "message", "traceId" }`):** `401`, `403`, `404` (POD/verification code not found), `429`.
- **Database, Cache & Event Specifications:**
  - **PostgreSQL & Storage:** `trips` (`status` -> `'COMPLETED'`), `shipments` (`status` -> `'COMPLETED'`), `pods`, `trip_events`, MinIO short-lived pre-signed GET URLs.

---

## Module M11: Live GPS Tracking & Geofencing (`M11-Tracking`)

### `US-M11-01` — Driver App Streams REST Batch GPS Pings with Offline Buffering
- **Story ID:** `US-M11-01`
- **Title & Priority:** Driver App Streams REST Batch GPS Pings with Offline Buffering (`P0 - MVP`) | **Story Points:** `8` | **Target Portal/App:** Driver App (Mobile Only), M11 Tracking Service
- **User Story:** As a `DRIVER`, I want the Driver App to buffer GPS coordinates offline during poor cellular coverage and upload them in batches via REST, so that no route telemetry is lost.
- **Acceptance Criteria:**
  - **Given** an active trip in `IN_TRANSIT` (or `EN_ROUTE_TO_PICKUP` / `PICKED_UP`),
  - **When** the Driver App sends `POST /api/v1/tracking/trips/{tripId}/pings` with 1–500 points `[{ts, lat, lng, speed, heading, isMock, battery, source: 'DRIVER_APP'}]`,
  - **Then** `IngestPingsUseCase` filters out points with GPS accuracy `> 100m`, updates Redis `veh:{vehicleId}:loc` only if the incoming `ts` is newer than the cached `ts`, publishes `LocationUpdatedEvent` (`EVT-30`) to Kafka, batch-inserts the points into TimescaleDB `location_pings` hypertable, and returns `202 Accepted`.
  - **Given** the trip is already `DELIVERED`, `COMPLETED`, or `CANCELLED`,
  - **When** `POST /api/v1/tracking/trips/{tripId}/pings` is called,
  - **Then** the Tracking Service rejects the batch with `409 Conflict` (`ERR-TRK-TRIP_NOT_ACTIVE`).
- **Step-by-Step User & System Flow:**
  1. While a trip is active (`EN_ROUTE_TO_PICKUP`, `ARRIVED_AT_PICKUP`, `PICKED_UP`, `IN_TRANSIT`, `ARRIVED_AT_DROP`), the Driver App samples GPS every 2–5 seconds and buffers points locally when offline.
  2. When connectivity is available, the Driver App flushes 1–500 points via `POST /api/v1/tracking/trips/{tripId}/pings`.
  3. `TrackingController` (`com.transtrack.tracking.api`) authenticates `DRIVER` JWT and calls `IngestPingsUseCase`.
  4. `IngestPingsUseCase` verifies the trip is active (`409 ERR-TRK-TRIP_NOT_ACTIVE` if `DELIVERED`, `COMPLETED`, or `CANCELLED`), validates batch size (`1..500`), and filters out points with `accuracy > 100m`.
  5. Compares the newest valid point's `ts` against Redis `veh:{vehicleId}:loc`; updates Redis only if `incoming.ts > cached.ts`.
  6. Broadcasts latest point to WebSocket STOMP (`/topic/trip/{tripId}/location` and `/topic/fleet/{ownerId}`), publishes `LocationUpdatedEvent` (`EVT-30`) to Kafka, and batch-inserts points into TimescaleDB `location_pings` hypertable (`ON CONFLICT (ts, trip_id) DO NOTHING`).
  7. Returns `202 Accepted`. Driver App purges the acknowledged points from its local offline buffer.
- **UI/UX & Client Validation Rules:**
  - **App:** Driver App (Mobile Only) -> Background Location Service & Active Trip header.
  - **Indicators:** Subtle GPS status pill (`GPS Active` / `Offline: X pings buffered`), battery-aware sampling, mock-location warning if `isMock = true` is detected.
- **API Contract & Error Handling:**
  - **Endpoint:** `POST /api/v1/tracking/trips/{tripId}/pings` | **Auth/Roles:** Bearer JWT, `DRIVER`
  - **Request Payload:** `{ "points": [{ "ts": "ISO-8601", "lat": 19.0760, "lng": 72.8777, "speed": 54.2, "heading": 180.0, "accuracy": 12.5, "isMock": false, "battery": 82, "source": "DRIVER_APP" }] }` (array size `1..500`).
  - **Response (`202 Accepted`):** `{ "acceptedCount": 10, "filteredCount": 1, "serverTime": "ISO-8601" }`
  - **Error Responses (`{ "code", "message", "traceId" }`):** `400` (empty batch or `> 500` points or invalid lat/lng), `401`, `403`, `404` (trip not found), `409` (`ERR-TRK-TRIP_NOT_ACTIVE`), `429`.
- **Database, Cache & Event Specifications:**
  - **TimescaleDB Hypertable:** `location_pings` (`PRIMARY KEY (ts, trip_id)`, 7-day compression, `source IN ('DRIVER_APP', 'TELEMATICS')`).
  - **Redis Keys:** `veh:{vehicleId}:loc` (latest `{ lat, lng, speedKmh, headingDeg, ts, tripId }`).
  - **Kafka Events:** Publishes `EVT-30` (`LocationUpdatedEvent`).

---

### `US-M11-02` — Live Map Tracking via WebSocket STOMP (`<= 2s` Latency)
- **Story ID:** `US-M11-02`
- **Title & Priority:** Live Map Tracking via WebSocket STOMP (`<= 2s` Latency) (`P0 - MVP`) | **Story Points:** `8` | **Target Portal/App:** Customer Portal (`/customer`), Owner Portal (`/owner`), Public Pages (`/track/{token}`), Customer/Owner Apps
- **User Story:** As a `CUSTOMER`, `OWNER`, or `PUBLIC` consignee, I want to watch the vehicle move smoothly on an OpenStreetMap map with live OSRM ETA updates, so that I know the exact shipment location and arrival time.
- **Acceptance Criteria:**
  - **Given** a client subscribed via WSS/Traefik to STOMP `/topic/trip/{tripId}/location` (or `/topic/fleet/{ownerId}` for Owners),
  - **When** the Tracking Service ingests new GPS pings for `tripId`,
  - **Then** it broadcasts `{tripId, vehicleId, lat, lng, speedKmh, headingDeg, etaMin, ts}` to `/topic/trip/{tripId}/location` and `{vehicleId, status, lat, lng, tripId, ts}` to `/topic/fleet/{ownerId}` within `<= 2s` end-to-end latency,
  - **And** `OsrmEtaCalculator` recalculates ETA via OSRM every 2 minutes (or on route deviation), caching the result in Redis `trip:{tripId}:eta`.
- **Step-by-Step User & System Flow:**
  1. `CUSTOMER`, `OWNER`, or `PUBLIC` user opens `/customer/trips/{tripId}`, `/owner/fleet`, or `/track/{token}`.
  2. Client fetches initial vehicle position from Redis (`veh:{vehicleId}:loc`) and ETA (`trip:{tripId}:eta`), renders the Leaflet/MapLibre OSM map, and establishes a WSS/STOMP connection via Traefik.
  3. Client subscribes to `/topic/trip/{tripId}/location` (or `/topic/fleet/{ownerId}` for Owners).
  4. When `IngestPingsUseCase` receives a new ping, `OsrmEtaCalculator` returns the cached ETA from Redis `trip:{tripId}:eta` (recalculating via OSRM every 2 minutes or on route deviation).
  5. Tracking Service broadcasts the update to `/topic/trip/{tripId}/location` and `/topic/fleet/{ownerId}` within `<= 2s` (observability alert raised if ingest-to-STOMP latency exceeds `1500ms`).
  6. Client smoothly interpolates the vehicle marker along the route and updates the ETA & speed readout.
- **UI/UX & Client Validation Rules:**
  - **Routes:** `/customer/trips/{tripId}`, `/owner/fleet`, `/track/{token}` (Public) | Customer/Owner Apps.
  - **Map & Controls:** Leaflet/OSM (Web) or MapLibre/OSM (Mobile) with rotated truck icon (`headingDeg`), live ETA badge (`"Arriving in ~45 mins"`), and automatic STOMP reconnect with backoff if WSS drops.
- **API Contract & Error Handling:**
  - **STOMP Topics (over WSS):**
    - `/topic/trip/{tripId}/location` -> `{ "tripId": "uuid", "vehicleId": "uuid", "lat": 19.07, "lng": 72.87, "speedKmh": 54.2, "headingDeg": 180.0, "etaMin": 45, "ts": "ISO-8601" }`
    - `/topic/fleet/{ownerId}` -> `{ "vehicleId": "uuid", "status": "ON_TRIP", "lat": 19.07, "lng": 72.87, "tripId": "uuid", "ts": "ISO-8601" }`
  - **Auth/Error:** STOMP `CONNECT` validates JWT (or scoped public `/track/{token}` token); unauthorized subscriptions are rejected at the STOMP broker interceptor.
- **Database, Cache & Event Specifications:**
  - **Redis Keys:** `veh:{vehicleId}:loc`, `trip:{tripId}:eta` (TTL `2m`, refreshed by `OsrmEtaCalculator`).
  - **External OSS:** OSRM routing engine for ETA recalculation.

---

### `US-M11-03` — Automated Geofence, Route Deviation, Long Stop & GPS Lost Alerts
- **Story ID:** `US-M11-03`
- **Title & Priority:** Automated Geofence, Route Deviation, Long Stop & GPS Lost Alerts (`P1`) | **Story Points:** `5` | **Target Portal/App:** M11 Tracking Service, Admin Portal (`/admin`)
- **User Story:** As an `ADMIN_OPS` operator or `OWNER`, I want the Tracking Service to automatically detect geofence entry/exit, route deviations, long stops, overspeeding, and GPS loss, so that operational anomalies are caught immediately.
- **Acceptance Criteria:**
  - **Given** an active trip with `PICKUP` and `DROP` rows in `geofences` (`radius_m = 200`) and an expected OSRM route,
  - **When** `AlertEngine` evaluates incoming `location_pings` (or detects missing pings),
  - **Then** it persists a `tracking_alerts` record (`alert_type` in `'DEVIATION'`, `'LONG_STOP'`, `'OVERSPEED'`, `'GPS_LOST'`, `'GEOFENCE_ENTER'`, `'GEOFENCE_EXIT'` with `metadata` JSONB), publishes the alert to Kafka, and broadcasts it to STOMP `/topic/admin/control-tower`.
- **Step-by-Step User & System Flow:**
  1. `GeofenceService` and `AlertEngine` (`com.transtrack.tracking.domain`) evaluate each ingested ping batch (and a scheduled watchdog checks active trips for missing pings).
  2. `GeofenceService` checks PostGIS `ST_DWithin` against `geofences` (`PICKUP` and `DROP`, `radius_m = 200`), detecting `GEOFENCE_ENTER` / `GEOFENCE_EXIT`.
  3. `AlertEngine` evaluates off-corridor distance against the expected OSRM route (`DEVIATION`), stationary duration (`LONG_STOP`), speed threshold (`OVERSPEED`), and ping silence (`GPS_LOST`).
  4. When triggered, `AlertEngine` inserts a row into `tracking_alerts` (`trip_id`, `vehicle_id`, `alert_type`, `metadata` JSONB, `created_at`).
  5. Tracking Service publishes the alert event to Kafka (for `M13-Notifications` and `M10-Trip` geofence state transitions) and broadcasts it to STOMP `/topic/admin/control-tower`.
- **UI/UX & Client Validation Rules:**
  - **Route:** `/admin/control-tower` (Admin Portal) & `/owner/fleet` alerts feed.
  - **Display:** Color-coded severity badges (`GPS_LOST` / `DEVIATION` high severity, `LONG_STOP` / `OVERSPEED` medium, `GEOFENCE_*` info) with timestamp and `tripId` link.
- **API Contract & Error Handling:**
  - **STOMP Topic:** `/topic/admin/control-tower` (Roles: `ADMIN_SUPER`, `ADMIN_OPS`, `ADMIN_SUPPORT`) -> `{ "alertId": "uuid", "tripId": "uuid", "vehicleId": "uuid", "alertType": "DEVIATION|LONG_STOP|OVERSPEED|GPS_LOST|GEOFENCE_ENTER|GEOFENCE_EXIT", "metadata": {}, "createdAt": "ISO-8601" }`
  - **REST Query:** `GET /api/v1/tracking/trips/{tripId}/alerts` (`200 OK`, `401`, `403`, `404`).
- **Database, Cache & Event Specifications:**
  - **PostgreSQL/PostGIS Tables:** `geofences` (`trip_id`, `fence_type`, `center_point`, `radius_m = 200`), `tracking_alerts` (`id`, `trip_id`, `vehicle_id`, `alert_type CHECK (...)`, `metadata JSONB`, `created_at`).
  - **Kafka Events:** Publishes tracking alert events consumed by `M10-Trip` and `M13-Notifications`.

---

### `US-M11-04` — Historical Trip Breadcrumb Replay from TimescaleDB
- **Story ID:** `US-M11-04`
- **Title & Priority:** Historical Trip Breadcrumb Replay from TimescaleDB (`P2`) | **Story Points:** `3` | **Target Portal/App:** Admin Portal (`/admin`), Customer Portal (`/customer`), Owner Portal (`/owner`)
- **User Story:** As an `ADMIN_OPS`, `OWNER`, or `CUSTOMER`, I want to replay a completed trip's historical GPS route from TimescaleDB, so that I can audit transit paths, stops, and delivery disputes.
- **Acceptance Criteria:**
  - **Given** a trip with persisted rows in `location_pings` (TimescaleDB hypertable),
  - **When** an authorized user requests the trip replay timeline,
  - **Then** the system queries `location_pings` by `trip_id` ordered by `ts ASC` (excluding `is_mock = TRUE` or flagging them) and renders the breadcrumb polyline and `tracking_alerts` markers on Leaflet/OSM.
- **Step-by-Step User & System Flow:**
  1. `ADMIN_OPS`, `OWNER`, or `CUSTOMER` opens a trip's detail page and clicks **Route Replay**.
  2. Client calls `GET /api/v1/tracking/trips/{tripId}/replay` (with optional `includeMock` flag for Admin).
  3. Tracking Service verifies authorization for `tripId`, queries TimescaleDB `location_pings` (`WHERE trip_id = :tripId ORDER BY ts ASC`) using `idx_location_pings_trip_ts`, and fetches `tracking_alerts` (`idx_tracking_alerts_trip_created`).
  4. Non-admin views exclude `is_mock = TRUE` points (or Admin views flag them explicitly); returns `200 OK` with ordered waypoints and alert markers.
  5. Leaflet/OSM renders the full breadcrumb polyline, alert pins, and a Play/Pause timeline scrubber (`1x`, `2x`, `5x`).
- **UI/UX & Client Validation Rules:**
  - **Routes:** `/admin/trips/{tripId}/replay`, `/customer/trips/{tripId}`, `/owner/trips/{tripId}`.
  - **Controls:** Timeline scrubber, Play/Pause button, speed selector (`1x`, `2x`, `5x`), alert marker toggles.
  - **Empty State:** `"No GPS breadcrumb data recorded for this trip."`
- **API Contract & Error Handling:**
  - **Endpoint:** `GET /api/v1/tracking/trips/{tripId}/replay` | **Auth/Roles:** Bearer JWT, `ADMIN_*`, `OWNER` (own trip), `CUSTOMER` (own trip)
  - **Response (`200 OK`):** `{ "tripId": "uuid", "points": [{ "ts": "ISO-8601", "lat": 19.07, "lng": 72.87, "speedKmh": 50.0, "headingDeg": 180.0, "isMock": false }], "alerts": [{ "alertType": "LONG_STOP", "createdAt": "ISO-8601", "metadata": {} }] }`
  - **Error Responses (`{ "code", "message", "traceId" }`):** `401`, `403`, `404` (trip not found), `429`.
- **Database, Cache & Event Specifications:**
  - **TimescaleDB & PostgreSQL:** `location_pings` (`PRIMARY KEY (ts, trip_id)`, `idx_location_pings_trip_ts`), `tracking_alerts` (`idx_tracking_alerts_trip_created`).

---

## Module M12: Incidents & Exceptions (`M12-Incidents`)

### `US-M12-01` — Driver Reports In-Transit Breakdown, Accident, or Delay Incident
- **Story ID:** `US-M12-01`
- **Title & Priority:** Driver Reports In-Transit Breakdown, Accident, or Delay Incident (`P1`) | **Story Points:** `5` | **Target Portal/App:** Driver App (Mobile Only)
- **User Story:** As a `DRIVER`, I want to report an in-transit breakdown, accident, or roadblock incident with photos and current GPS coordinates from the Driver App, so that the Owner and Platform Ops can arrange assistance or rerouting.
- **Acceptance Criteria:**
  - **Given** a driver executing an active trip (`EN_ROUTE_TO_PICKUP`, `PICKED_UP`, or `IN_TRANSIT`),
  - **When** the `DRIVER` submits an incident report with category (`BREAKDOWN`, `ACCIDENT`, `DELAY`, `WEATHER`), description, GPS coordinates, and optional MinIO photo URLs,
  - **Then** the Core Service records the incident linked to `trip_id` and `vehicle_id`, publishes an incident domain event to Kafka, and notifies the `OWNER` and `ADMIN_OPS`.
- **Step-by-Step User & System Flow:**
  1. `DRIVER` taps **Report Incident** on the Active Trip screen in the Driver App.
  2. Driver selects category (`BREAKDOWN`, `ACCIDENT`, `DELAY`, `WEATHER`), enters a description, attaches optional photos (uploaded to MinIO private bucket), and confirms current GPS coordinates.
  3. Driver App disables the submit button and calls `POST /api/v1/trips/{tripId}/incidents`.
  4. Core Service (`M12-Incidents` in `com.transtrack.core`) verifies `DRIVER` assignment and active trip status (`EN_ROUTE_TO_PICKUP`, `ARRIVED_AT_PICKUP`, `PICKED_UP`, `IN_TRANSIT`, `ARRIVED_AT_DROP`).
  5. Core Service persists the incident linked to `trip_id` and `vehicle_id`, appends a `trip_events` audit record, publishes the incident domain event to Kafka (consumed by `M13-Notifications` and `M24-Admin`), and returns `201 Created`.
  6. Driver App displays `"Incident reported. Owner and Support have been notified."`
- **UI/UX & Client Validation Rules:**
  - **App:** Driver App (Mobile Only) -> **Report Incident**.
  - **Controls:** Category chips (`BREAKDOWN`, `ACCIDENT`, `DELAY`, `WEATHER`), description textarea (`required`), optional camera/photo attachments, **Submit Incident** button.
  - **Inline Validation:** `"Select an incident category"`, `"Describe the issue so support can assist"`.
- **API Contract & Error Handling:**
  - **Endpoint:** `POST /api/v1/trips/{tripId}/incidents` | **Auth/Roles:** Bearer JWT, `DRIVER`
  - **Request Payload:** `{ "category": "BREAKDOWN|ACCIDENT|DELAY|WEATHER", "description": "string", "location": { "lat": 19.07, "lng": 72.87 }, "photoUrls": ["minio://incidents/..."] }`
  - **Response (`201 Created`):** `{ "incidentId": "uuid", "tripId": "uuid", "status": "OPEN", "createdAt": "ISO-8601" }`
  - **Error Responses (`{ "code", "message", "traceId" }`):** `400`, `401`, `403`, `404`, `409` (trip not active), `429`.
- **Database, Cache & Event Specifications:**
  - **PostgreSQL & Storage:** `M12-Incidents` incident record linked to `trip_id` and `vehicle_id`, `trip_events`, MinIO private bucket for incident photos.
  - **Kafka Events:** Publishes incident domain event consumed by `M13-Notifications` and `M24-Admin`.

---

### `US-M12-02` — Admin Control Tower Monitors & Triages Live Alerts and Incidents
- **Story ID:** `US-M12-02`
- **Title & Priority:** Admin Control Tower Monitors & Triages Live Alerts and Incidents (`P1`) | **Story Points:** `3` | **Target Portal/App:** Admin Portal (`/admin`)
- **User Story:** As an `ADMIN_OPS` or `ADMIN_SUPPORT` operator, I want to monitor live `tracking_alerts` and driver-reported incidents on the Control Tower map and mark them as acknowledged/resolved, so that SLA breaches and safety issues are managed promptly.
- **Acceptance Criteria:**
  - **Given** an `ADMIN_OPS` user connected to `/admin` Control Tower subscribed to STOMP `/topic/admin/control-tower`,
  - **When** a `DEVIATION`, `LONG_STOP`, `GPS_LOST` alert or driver incident arrives,
  - **Then** the alert/incident appears on the live Control Tower dashboard with `tripId`, `vehicleId`, and `metadata`, allowing the operator to log triage notes and update resolution status.
- **Step-by-Step User & System Flow:**
  1. `ADMIN_OPS`, `ADMIN_SUPPORT`, or `ADMIN_SUPER` opens `/admin/control-tower`.
  2. React UI loads open `tracking_alerts` and `M12` incidents via REST and subscribes via WSS to STOMP `/topic/admin/control-tower`.
  3. Incoming `DEVIATION`, `LONG_STOP`, `OVERSPEED`, `GPS_LOST`, `GEOFENCE_*` alerts and driver incidents appear immediately in the live queue and pulse on the Leaflet/OSM map.
  4. Operator clicks an alert/incident, inspects `tripId`, `vehicleId`, `metadata`, and photos, enters triage notes, and selects **Acknowledge** or **Resolve**.
  5. Client sends `PATCH /api/v1/admin/incidents/{id}` (or alert triage endpoint), updating status and logging operator user ID + notes, returning `200 OK`.
- **UI/UX & Client Validation Rules:**
  - **Route:** `/admin/control-tower` (Admin Portal).
  - **Controls:** Filter by alert/incident type, live Leaflet/OSM map, triage drawer with **Acknowledge** / **Resolve** buttons and mandatory triage notes on resolution.
  - **Validation:** `"Please enter triage notes before resolving."`
- **API Contract & Error Handling:**
  - **STOMP Topic:** `/topic/admin/control-tower` (Roles: `ADMIN_SUPER`, `ADMIN_OPS`, `ADMIN_SUPPORT`).
  - **Endpoint:** `PATCH /api/v1/admin/incidents/{id}` | **Auth/Roles:** Bearer JWT, `ADMIN_SUPER`, `ADMIN_OPS`, `ADMIN_SUPPORT`
  - **Request Payload:** `{ "status": "ACKNOWLEDGED|RESOLVED", "triageNotes": "string" }`
  - **Response (`200 OK`):** `{ "incidentId": "uuid", "status": "ACKNOWLEDGED|RESOLVED", "updatedAt": "ISO-8601" }`
  - **Error Responses (`{ "code", "message", "traceId" }`):** `400`, `401`, `403`, `404`, `409`, `429`.
- **Database, Cache & Event Specifications:**
  - **PostgreSQL Tables:** `tracking_alerts`, `M12` incident records (`status`, `triage_notes`, `resolved_by`).

---

### `US-M12-03` — Flag Damaged/Short POD Remarks for Claims & Support Review
- **Story ID:** `US-M12-03`
- **Title & Priority:** Flag Damaged/Short POD Remarks for Claims & Support Review (`P2`) | **Story Points:** `3` | **Target Portal/App:** Customer Portal (`/customer`), Vehicle Owner Portal (`/owner`), Admin Portal (`/admin`)
- **User Story:** As a `CUSTOMER` or `ADMIN_SUPPORT`, I want trips delivered with `DAMAGED`, `SHORT`, `WET`, or `TAMPERED` POD remarks to automatically open an exception/incident record, so that cargo claims and escrow holds are handled fairly.
- **Acceptance Criteria:**
  - **Given** a driver submits `POST /api/v1/trips/{tripId}/pod` with `pods.remarks IN ('DAMAGED', 'SHORT', 'WET', 'TAMPERED')`,
  - **When** `TripDeliveredEvent` (`EVT-20`) is processed,
  - **Then** `M12-Incidents` automatically flags the trip/shipment for exception review by `ADMIN_SUPPORT` and pauses automatic escrow release until resolved.
- **Step-by-Step User & System Flow:**
  1. Driver submits POD (`POST /api/v1/trips/{tripId}/pod`) with `remarks` in `('DAMAGED', 'SHORT', 'WET', 'TAMPERED')`.
  2. Core Service persists `pods`, sets `trips.status = 'DELIVERED'`, and publishes `TripDeliveredEvent` (`EVT-20`) containing `remarks`.
  3. `M12-Incidents` consumes `EVT-20`; seeing non-`OK` POD remarks, it automatically creates an exception/incident record linked to `trip_id` and `shipment_id` and emits an exception flag to `M14-Payments` / `M16-Claims` to hold automatic escrow settlement.
  4. `ADMIN_SUPPORT` sees the flagged exception in `/admin/control-tower` (and `/customer` / `/owner` see `"Delivery Exception Under Review"` on the trip).
  5. Once `ADMIN_SUPPORT` resolves the exception/claim, escrow settlement (`M14`) can proceed and the trip transitions to `COMPLETED`.
- **UI/UX & Client Validation Rules:**
  - **Routes:** `/admin/control-tower`, `/customer/trips/{tripId}`, `/owner/trips/{tripId}`.
  - **Display:** Amber/red `"POD Exception: {remarks} — Under Support Review"` banner; automatic escrow release indicator shows `"Paused pending review"`.
- **API Contract & Error Handling:**
  - **Event-Driven Trigger:** `EVT-20` (`TripDeliveredEvent`) with `remarks != 'OK'`.
  - **Admin Resolution:** `PATCH /api/v1/admin/incidents/{id}` (Roles: `ADMIN_SUPPORT`, `ADMIN_OPS`, `ADMIN_SUPER`).
- **Database, Cache & Event Specifications:**
  - **PostgreSQL Tables:** `pods` (`remarks CHECK (remarks IN ('OK', 'DAMAGED', 'SHORT', 'WET', 'TAMPERED'))`), `trips`, `shipments`, `M12` incident records.
  - **Kafka Events:** Consumes `EVT-20` (`TripDeliveredEvent`); integrates `M10-Trip` -> `M12-Incidents` -> `M16-Claims` / `M14-Payments`.

---

## Module M13: Notifications & Webhooks (`M13-Notifications`)

### `US-M13-01` — Multi-Channel Dispatch of Booking & 30-Min Hold Reminders
- **Story ID:** `US-M13-01`
- **Title & Priority:** Multi-Channel Dispatch of Booking & 30-Min Hold Reminders (`P0 - MVP`) | **Story Points:** `3` | **Target Portal/App:** Notification Service (`M13`), Owner App, Customer App
- **User Story:** As a `OWNER` or `CUSTOMER`, I want to receive timely push, email, or SMS notifications for new booking requests, 30-minute hold reminders, and acceptance/rejection decisions, so that I never miss a response deadline.
- **Acceptance Criteria:**
  - **Given** the Core Service publishes `RequestCreatedEvent` (`EVT-09`), `RequestAcceptedEvent` (`EVT-11`), or Quartz fires `HoldReminderJob` (`JOB-01`),
  - **When** the `Notification Service` consumes the event from Apache Kafka,
  - **Then** it dispatches a push notification (and email/SMS per user preference) to the target `OWNER` or `CUSTOMER` with deep-link metadata (`requestId`, `listingId`, `hold_expires_at`).
- **Step-by-Step User & System Flow:**
  1. Core Service publishes `RequestCreatedEvent` (`EVT-09`), `RequestAcceptedEvent` (`EVT-11`), or request rejection/expiry, or Quartz fires `HoldReminderJob` (`JOB-01`) before `hold_expires_at`.
  2. Standalone `Notification Service` (`M13`) consumes the event from Apache Kafka.
  3. `M13` looks up user contact details and channel preferences (`owner_settings.notify_via_push`, `notify_via_sms`, email/push tokens).
  4. `M13` renders the localized template with deep-link metadata (`requestId`, `listingId`, `hold_expires_at`) and dispatches via Push / SMS / Email gateways (using idempotent event ID deduplication).
  5. Tapping the push notification opens `/owner/requests/{requestId}` or `/customer/requests/{requestId}` in the app/portal.
- **UI/UX & Client Validation Rules:**
  - **Apps/Portals:** Owner App, Customer App, `/owner`, `/customer`.
  - **Preferences:** Owners configure `notify_via_sms` and `notify_via_push` in `/owner/settings` (`owner_settings`).
- **API Contract & Error Handling:**
  - **Async Consumer:** Kafka consumer in `Notification Service` (`M13`); failures retry with dead-letter topic (DLT) fallback without blocking Core Service transactions.
- **Database, Cache & Event Specifications:**
  - **PostgreSQL Tables:** `owner_settings` (`notify_via_sms`, `notify_via_push`), `users` (`phone`, `email`).
  - **Quartz & Kafka:** `JOB-01` (`HoldReminderJob`), `EVT-09` (`RequestCreatedEvent`), `EVT-11` (`RequestAcceptedEvent`).

---

### `US-M13-02` — Real-Time Trip Milestone, Geofence Arrival & Return-Load Alerts
- **Story ID:** `US-M13-02`
- **Title & Priority:** Real-Time Trip Milestone, Geofence Arrival & Return-Load Alerts (`P0 - MVP`) | **Story Points:** `3` | **Target Portal/App:** Notification Service (`M13`), Customer App, Owner App
- **User Story:** As a `CUSTOMER` or `OWNER`, I want instant notifications when the driver arrives at pickup/drop geofences, confirms pickup, completes POD, or triggers the return-load prompt, so that all parties stay informed without polling.
- **Acceptance Criteria:**
  - **Given** Kafka receives `TripCreatedEvent` (`EVT-16`), `PickupConfirmed` (`EVT-19`), `TripDeliveredEvent` (`EVT-20`), or `GEOFENCE_ENTER` from `M11-Tracking`,
  - **When** the `Notification Service` processes the event,
  - **Then** it sends milestone notifications to the `CUSTOMER` (including `/track/{token}` link on pickup) and sends the `AVAILABLE_FOR_RETURN_LOAD` prompt notification to the `OWNER` upon `EVT-20`.
- **Step-by-Step User & System Flow:**
  1. Core Service publishes `EVT-16` (`TripCreatedEvent`), `EVT-19` (`PickupConfirmed`), `EVT-20` (`TripDeliveredEvent`), or `M11-Tracking` publishes `GEOFENCE_ENTER` (`PICKUP` or `DROP`) to Kafka.
  2. `Notification Service` (`M13`) consumes the event and resolves target recipients (`DRIVER` on `EVT-16`, `CUSTOMER` on `GEOFENCE_ENTER` / `EVT-19` / `EVT-20`, `OWNER` on `EVT-20` return-load prompt).
  3. On `EVT-19` (`PickupConfirmed`), `M13` includes the public `/track/{token}` URL in the customer's SMS/email/push notification.
  4. On `EVT-20` (`TripDeliveredEvent`), `M13` sends the `"Publish Return Load from Drop Location?"` prompt notification to the `OWNER` linking to `/owner/trips/{tripId}/return-load`.
- **UI/UX & Client Validation Rules:**
  - **Apps/Portals:** Customer App, Owner App, Driver App, `/track/{token}`.
  - **Display:** Notification messages show human-readable trip codes and direct action links (`/track/{token}`, `/owner/trips/{tripId}/return-load`).
- **API Contract & Error Handling:**
  - **Async Consumer:** Kafka consumer in `Notification Service` (`M13`) with idempotent event deduplication and DLT on permanent delivery failure.
- **Database, Cache & Event Specifications:**
  - **Kafka Events:** `EVT-16` (`TripCreatedEvent`), `EVT-19` (`PickupConfirmed`), `EVT-20` (`TripDeliveredEvent`), `GEOFENCE_ENTER` (`M11-Tracking`).

---

### `US-M13-03` — Partner ERP Webhook Dispatch for `PARTNER_API` Tenants
- **Story ID:** `US-M13-03`
- **Title & Priority:** Partner ERP Webhook Dispatch for `PARTNER_API` Tenants (`P2`) | **Story Points:** `5` | **Target Portal/App:** Notification Service (`M13`), Partner REST API (`PARTNER_API`)
- **User Story:** As a `PARTNER_API` integrator, I want to receive signed webhook callbacks for booking status changes, trip milestones, and tracking alerts, so that our ERP stays synchronized in real time.
- **Acceptance Criteria:**
  - **Given** a booking or trip belongs to a `PARTNER_API` company with a registered webhook URL,
  - **When** `EVT-11`, `EVT-19`, `EVT-20`, or `tracking_alerts` events are consumed by the `Notification Service`,
  - **Then** it dispatches an HTTPS POST webhook signed with an HMAC header and retries with exponential backoff on `5xx` or timeout responses.
- **Step-by-Step User & System Flow:**
  1. `Notification Service` (`M13`) consumes `EVT-11` (`RequestAcceptedEvent`), `EVT-19` (`PickupConfirmed`), `EVT-20` (`TripDeliveredEvent`), or `tracking_alerts` events from Kafka.
  2. `M13` checks if the associated `company_id` / `PARTNER_API` tenant has an active registered HTTPS webhook endpoint and HMAC secret.
  3. `M13` constructs the JSON webhook payload (`eventId`, `eventType`, `occurredAt`, `data`), computes the HMAC-SHA256 signature over the timestamp + body, and sends an HTTPS `POST` with signature headers.
  4. On `2xx` response, `M13` marks the delivery as succeeded.
  5. On `5xx` or network timeout, `M13` retries with exponential backoff up to the configured max attempts before logging failure / alerting the tenant.
- **UI/UX & Client Validation Rules:**
  - **Target:** Headless Partner Webhook Consumer (webhook URL and secret managed in Business/Admin API settings).
  - **Validation:** Only `https://` webhook URLs are accepted during tenant configuration.
- **API Contract & Error Handling:**
  - **Outbound Webhook:** `POST <partner-webhook-url>`
  - **Headers:** `Content-Type: application/json`, `X-TransTrack-Event: <eventType>`, `X-TransTrack-Timestamp: <ISO-8601>`, `X-TransTrack-Signature: <HMAC-SHA256>`
  - **Payload:** `{ "eventId": "uuid", "eventType": "EVT-11|EVT-19|EVT-20|TRACKING_ALERT", "occurredAt": "ISO-8601", "data": { ... } }`
  - **Retry Policy:** Exponential backoff on `5xx` / timeout; `4xx` (except `429`) treated as non-retryable client error.
- **Database, Cache & Event Specifications:**
  - **PostgreSQL Tables:** `user_roles` (`role = 'PARTNER_API'`, `company_id`), `booking_requests` (`company_id`), `tracking_alerts`.
  - **Kafka Events:** Consumes `EVT-11`, `EVT-19`, `EVT-20`, and `tracking_alerts` events.
