# User Stories: Marketplace, Trips & Live Tracking (`M06`–`M13`)

**Project:** TransTrack — 100% Open-Source Goods Transport & Vehicle Booking Platform  
**Scope:** 3-Layer Marketplace (`M06-Listing`, `M07-LoadBoard`, `M08-Request`, `M09-ReturnLoad`), Trip Execution & Live Tracking (`M10-Trip`, `M11-Tracking`, `M12-Incidents`), and Notifications (`M13-Notifications`).  
**Source References:** [HLD.md](file:///c:/Chari_Local/TrainingPPT/docs/HLD.md) | [LLD.md](file:///c:/Chari_Local/TrainingPPT/docs/LLD.md)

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
  - **Given** an authenticated `OWNER` with a vehicle in `vehicles.status = 'AVAILABLE'` and `is_verified = TRUE`,
  - **When** the owner submits `POST /api/v1/listings` with `Idempotency-Key`, `vehicleId`, `listing_type = 'REGULAR'`, `load_type` (`FTL` or `PTL`), `capacity_kg`, `capacity_m3`, `price_model` (`PER_TRIP`, `PER_TON`, `PER_KM`, `PER_PACKAGE`), `price_amount`, `available_location`, `available_from`, and `available_until`,
  - **Then** the Core Service inserts a row into `listings` with `remaining_kg = capacity_kg`, `remaining_m3 = capacity_m3`, and `status = 'ACTIVE'` (or `PENDING_REVIEW` if first listing/flagged), updates `vehicles.status = 'LISTED'`, publishes `ListingPublishedEvent` (`EVT-05`) to Kafka, and returns `201 Created`.
  - **Given** the vehicle has `is_verified = FALSE`,
  - **When** the owner submits `POST /api/v1/listings`,
  - **Then** the Core Service rejects the request with `422 Unprocessable Entity` and error code `ERR-LST-VEHICLE_NOT_VERIFIED`.
- **Technical Notes:**
  - **Endpoint:** `POST /api/v1/listings` (Role: `OWNER`, requires `Idempotency-Key` header).
  - **DB Tables:** `listings`, `vehicles` (PostGIS `GEOGRAPHY(Point, 4326)` for `available_location`).
  - **Events & State:** Publishes `EVT-05` (`ListingPublishedEvent`); `vehicles`: `AVAILABLE` -> `LISTED`; `listings`: `DRAFT` -> `PENDING_REVIEW` / `ACTIVE`.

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
- **Technical Notes:**
  - **Endpoint:** `GET /api/v1/listings/search` (Roles: `CUSTOMER`, `BIZ_*`).
  - **DB & Spatial Index:** `listings` using GiST index `idx_listings_geo_active` (`WHERE status = 'ACTIVE'`).
  - **External OSS Service:** OSRM routing engine + OpenStreetMap data.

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
- **Technical Notes:**
  - **DB Tables:** `listings` (`@Version` optimistic locking), `vehicles`.
  - **State Rules:** `ACTIVE` <-> `PAUSED`; `BOOKED` and `EXPIRED` are terminal states and cannot be resumed (`409 Conflict`).

---

### `US-M06-04` — Automated Listing Expiry via Quartz Scheduler
- **Story ID:** `US-M06-04`
- **Title & Priority:** Automated Listing Expiry via Quartz Scheduler (`P1`) | **Story Points:** `2` | **Target Portal/App:** Core Service (Quartz Scheduler) & Vehicle Owner Portal (`/owner`)
- **User Story:** As a `OWNER`, I want my listings to automatically expire once `available_until` passes, so that stale availability is removed from the marketplace and my vehicle returns to `AVAILABLE`.
- **Acceptance Criteria:**
  - **Given** an `ACTIVE` listing whose `available_until <= NOW()`,
  - **When** Quartz executes `ListingExpiryJob` (`JOB-04`),
  - **Then** `listings.status` transitions from `ACTIVE` to `EXPIRED`, `vehicles.status` transitions from `LISTED` to `AVAILABLE`, and `EVT-06` is published to Kafka.
- **Technical Notes:**
  - **Scheduler:** Quartz `ListingExpiryJob` (`JOB-04`) in `com.transtrack.core.listing`.
  - **DB Tables:** `listings`, `vehicles`.
  - **State Rules:** `ACTIVE` -> `EXPIRED` (terminal); `LISTED` -> `AVAILABLE`.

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
- **Technical Notes:**
  - **Endpoint:** `GET /api/v1/listings/search` (Roles: `CUSTOMER`, `BIZ_*`).
  - **DB & Cache:** `listings` joined with `vehicles`; PostGIS `ST_DWithin`; Redis search cache.
  - **UI Stack:** React 18 + Leaflet/OSM (Web), Flutter 3.x + MapLibre/OSM (Mobile).

---

### `US-M07-02` — Owner Views Nearby Demand & Return-Load Opportunities
- **Story ID:** `US-M07-02`
- **Title & Priority:** Owner Views Nearby Demand & Return-Load Opportunities (`P1`) | **Story Points:** `3` | **Target Portal/App:** Vehicle Owner Portal (`/owner`), Owner App
- **User Story:** As a `OWNER`, I want to view open customer demand and return-load opportunities near my vehicle's `home_base_point` or current drop location, so that I can maximize fleet utilization and minimize empty runs.
- **Acceptance Criteria:**
  - **Given** an `OWNER` has vehicles in `AVAILABLE` or `AVAILABLE_FOR_RETURN_LOAD` status,
  - **When** the owner opens the Load Board demand view,
  - **Then** the system queries geospatial proximity using PostGIS `ST_DWithin` around the vehicle's `home_base_point` or latest `veh:{vehicleId}:loc` in Redis, showing matching open requests and suggested lanes.
- **Technical Notes:**
  - **DB & Cache:** `vehicles` (`home_base_point`), `booking_requests` (`pickup_point`), Redis `veh:{vehicleId}:loc`.

---

### `US-M07-03` — Partner ERP Programmatic Load Board Query
- **Story ID:** `US-M07-03`
- **Title & Priority:** Partner ERP Programmatic Load Board Query (`P2`) | **Story Points:** `3` | **Target Portal/App:** Partner REST API (`PARTNER_API`)
- **User Story:** As a `PARTNER_API` integrator, I want to query active marketplace listings programmatically using a scoped API key, so that our corporate ERP can automate carrier discovery.
- **Acceptance Criteria:**
  - **Given** a valid `PARTNER_API` client with a scoped HMAC/API key,
  - **When** the ERP calls `GET /api/v1/listings/search` with pickup coordinates and `qty_kg`,
  - **Then** Traefik enforces rate limits and TLS, Core Service validates the `PARTNER_API` role, and returns `200 OK` with matching `ACTIVE` listings and OSRM distance/duration.
- **Technical Notes:**
  - **Endpoint:** `GET /api/v1/listings/search` (Role: `PARTNER_API`).
  - **Security:** Scoped HMAC/API keys via `user_roles` (`role = 'PARTNER_API'`), Traefik rate limiting.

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
- **Technical Notes:**
  - **Endpoint:** `POST /api/v1/listings/{id}/requests` (Roles: `CUSTOMER`, `BIZ_*`, requires `Idempotency-Key`).
  - **DB Tables:** `booking_requests`, `listings`.
  - **Scheduler & Events:** Quartz `JOB-03` (`ResponseWindowExpiryJob`); Kafka `EVT-09` (`RequestCreatedEvent`).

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
- **Technical Notes:**
  - **Endpoint:** `POST /api/v1/requests/{id}/hold` (Role: `OWNER`).
  - **DB Tables:** `booking_requests` (`hold_used`, `hold_expires_at`, `@Version`).
  - **Scheduler:** Quartz cancels `JOB-03`, schedules `JOB-01` & `JOB-02`.

---

### `US-M08-03` — Atomic Request Acceptance with Double-Booking Prevention
- **Story ID:** `US-M08-03`
- **Title & Priority:** Atomic Request Acceptance with Double-Booking Prevention (`P0 - MVP`) | **Story Points:** `8` | **Target Portal/App:** Vehicle Owner Portal (`/owner`), Owner App
- **User Story:** As a `OWNER`, I want to accept a booking request and assign a driver atomically, so that my vehicle is never double-booked even if two requests are accepted concurrently.
- **Acceptance Criteria:**
  - **Given** a booking request in `status IN ('REQUESTED', 'ON_HOLD')` and a valid linked driver,
  - **When** the `OWNER` calls `POST /api/v1/requests/{id}/accept` with `Idempotency-Key` and `{driverId}`,
  - **Then** inside a `@Transactional` block, `AcceptRequestUseCase` executes `SELECT * FROM booking_requests WHERE id = ? FOR UPDATE` and `SELECT * FROM listings WHERE id = ? FOR UPDATE` (checking JPA `@Version`),
  - **And** if valid: updates `booking_requests.status = 'ACCEPTED'`; for `FTL`, sets `listings.remaining_kg = 0`, `listings.status = 'BOOKED'`, `vehicles.status = 'BOOKED'`, and auto-declines competing requests to `AUTO_DECLINED` (for `PTL`, decrements `remaining_kg` and keeps `ACTIVE` if `> 0`); inserts `shipments` and `trips` (`status = 'DRIVER_ASSIGNED'`, `pickup_otp_hash`, `delivery_otp_hash`); cancels Quartz `JOB-01/02/03` and schedules `DriverAssignmentAckTimeoutJob` (`JOB-20`); publishes `EVT-11` (`RequestAcceptedEvent`) and `EVT-16` (`TripCreatedEvent`); returns `200 OK` with `tripId`.
  - **Given** a concurrent modification or insufficient `remaining_kg`,
  - **When** the transaction flushes,
  - **Then** it rolls back and returns `409 Conflict` (`OptimisticLockingFailureException` / `ERR-REQ-INVALID_STATE`).
- **Technical Notes:**
  - **Endpoint:** `POST /api/v1/requests/{id}/accept` (Role: `OWNER`, requires `Idempotency-Key`).
  - **Concurrency:** PostgreSQL `SELECT ... FOR UPDATE` + JPA `@Version`.
  - **DB Tables:** `booking_requests`, `listings`, `vehicles`, `shipments`, `trips`.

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
- **Technical Notes:**
  - **DB Tables:** `booking_requests`.
  - **State Rules:** `REQUESTED` -> `REJECTED` | `EXPIRED`; `ON_HOLD` -> `REJECTED` | `EXPIRED`.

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
- **Technical Notes:**
  - **DB Tables:** `trips`, `vehicles` (`status = 'AVAILABLE_FOR_RETURN_LOAD'`).
  - **Events:** `EVT-20` (`TripDeliveredEvent`).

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
- **Technical Notes:**
  - **Endpoint:** `POST /api/v1/trips/{tripId}/return-load` (Role: `OWNER`).
  - **DB Tables:** `listings` (`listing_type = 'RETURN_LOAD'`, `source_trip_id`), `vehicles`.
  - **State Rules:** `AVAILABLE_FOR_RETURN_LOAD` -> `LISTED` (on `YES`) or `AVAILABLE` (on `NO`).

---

### `US-M09-03` — Customer Books a `RETURN_LOAD` Listing
- **Story ID:** `US-M09-03`
- **Title & Priority:** Customer Books a `RETURN_LOAD` Listing (`P1`) | **Story Points:** `3` | **Target Portal/App:** Customer Portal (`/customer`), Business Portal (`/business`), Customer App
- **User Story:** As a `CUSTOMER` or `BIZ_BOOKER`, I want to discover and book `RETURN_LOAD` listings along a vehicle's return corridor, so that I can secure competitive backhaul rates while chaining the vehicle's next trip.
- **Acceptance Criteria:**
  - **Given** an `ACTIVE` listing with `listing_type = 'RETURN_LOAD'`,
  - **When** a customer searches via `GET /api/v1/listings/search` and submits `POST /api/v1/listings/{id}/requests`,
  - **Then** `booking_requests` is created with `request_type = 'RETURN_PICKUP'`, following the same Owner Hold/Accept (`SELECT ... FOR UPDATE`) and Trip execution chain.
- **Technical Notes:**
  - **Endpoints:** `GET /api/v1/listings/search`, `POST /api/v1/listings/{id}/requests`.
  - **DB Tables:** `listings` (`listing_type = 'RETURN_LOAD'`), `booking_requests` (`request_type = 'RETURN_PICKUP'`).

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
- **Technical Notes:**
  - **DB Tables:** `trips`, `vehicle_driver_links`, `geofences` (`radius_m = 200`).
  - **Scheduler:** Quartz `JOB-20` (`DriverAssignmentAckTimeoutJob`).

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
- **Technical Notes:**
  - **Endpoint:** `POST /api/v1/trips/{tripId}/pickup/confirm` (Role: `DRIVER`).
  - **DB & Storage:** `trips` (`pickup_otp_hash`), `vehicles`, MinIO private bucket for goods photos.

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
- **Technical Notes:**
  - **Endpoint:** `POST /api/v1/trips/{tripId}/pod` (Role: `DRIVER`).
  - **DB & Storage:** `pods`, `trips`, `vehicles`, MinIO (`signature_url`).
  - **Events:** `EVT-20` (`TripDeliveredEvent`).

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
- **Technical Notes:**
  - **UI/SSR:** Spring Boot Thymeleaf SSR (`/verify/{code}`), React portals (`/customer`, `/business`).
  - **Storage:** MinIO short-lived pre-signed URLs for POD signature/photos.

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
- **Technical Notes:**
  - **Endpoint:** `POST /api/v1/tracking/trips/{tripId}/pings` (Role: `DRIVER`).
  - **DB & Cache:** TimescaleDB `location_pings` hypertable (7-day compression), Redis `veh:{vehicleId}:loc`.
  - **Events:** Kafka `EVT-30` (`LocationUpdatedEvent`).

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
- **Technical Notes:**
  - **STOMP Topics:** `/topic/trip/{tripId}/location`, `/topic/fleet/{ownerId}`.
  - **Redis Keys:** `veh:{vehicleId}:loc`, `trip:{tripId}:eta`.
  - **SLA & Observability:** Alert raised if ingest-to-STOMP latency exceeds `1500ms`.

---

### `US-M11-03` — Automated Geofence, Route Deviation, Long Stop & GPS Lost Alerts
- **Story ID:** `US-M11-03`
- **Title & Priority:** Automated Geofence, Route Deviation, Long Stop & GPS Lost Alerts (`P1`) | **Story Points:** `5` | **Target Portal/App:** M11 Tracking Service, Admin Portal (`/admin`)
- **User Story:** As an `ADMIN_OPS` operator or `OWNER`, I want the Tracking Service to automatically detect geofence entry/exit, route deviations, long stops, overspeeding, and GPS loss, so that operational anomalies are caught immediately.
- **Acceptance Criteria:**
  - **Given** an active trip with `PICKUP` and `DROP` rows in `geofences` (`radius_m = 200`) and an expected OSRM route,
  - **When** `AlertEngine` evaluates incoming `location_pings` (or detects missing pings),
  - **Then** it persists a `tracking_alerts` record (`alert_type` in `'DEVIATION'`, `'LONG_STOP'`, `'OVERSPEED'`, `'GPS_LOST'`, `'GEOFENCE_ENTER'`, `'GEOFENCE_EXIT'` with `metadata` JSONB), publishes the alert to Kafka, and broadcasts it to STOMP `/topic/admin/control-tower`.
- **Technical Notes:**
  - **STOMP Topic:** `/topic/admin/control-tower` (Role: `ADMIN_*`).
  - **DB Tables:** `geofences`, `tracking_alerts`.

---

### `US-M11-04` — Historical Trip Breadcrumb Replay from TimescaleDB
- **Story ID:** `US-M11-04`
- **Title & Priority:** Historical Trip Breadcrumb Replay from TimescaleDB (`P2`) | **Story Points:** `3` | **Target Portal/App:** Admin Portal (`/admin`), Customer Portal (`/customer`), Owner Portal (`/owner`)
- **User Story:** As an `ADMIN_OPS`, `OWNER`, or `CUSTOMER`, I want to replay a completed trip's historical GPS route from TimescaleDB, so that I can audit transit paths, stops, and delivery disputes.
- **Acceptance Criteria:**
  - **Given** a trip with persisted rows in `location_pings` (TimescaleDB hypertable),
  - **When** an authorized user requests the trip replay timeline,
  - **Then** the system queries `location_pings` by `trip_id` ordered by `ts ASC` (excluding `is_mock = TRUE` or flagging them) and renders the breadcrumb polyline and `tracking_alerts` markers on Leaflet/OSM.
- **Technical Notes:**
  - **DB Table:** `location_pings` (TimescaleDB hypertable, `PRIMARY KEY (ts, trip_id)`), `tracking_alerts`.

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
- **Technical Notes:**
  - **Module:** `M12-Incidents` in `com.transtrack.core`.
  - **Storage & Events:** MinIO private bucket for incident photos; Kafka event consumed by `M13-Notifications` and `M24-Admin`.

---

### `US-M12-02` — Admin Control Tower Monitors & Triages Live Alerts and Incidents
- **Story ID:** `US-M12-02`
- **Title & Priority:** Admin Control Tower Monitors & Triages Live Alerts and Incidents (`P1`) | **Story Points:** `3` | **Target Portal/App:** Admin Portal (`/admin`)
- **User Story:** As an `ADMIN_OPS` or `ADMIN_SUPPORT` operator, I want to monitor live `tracking_alerts` and driver-reported incidents on the Control Tower map and mark them as acknowledged/resolved, so that SLA breaches and safety issues are managed promptly.
- **Acceptance Criteria:**
  - **Given** an `ADMIN_OPS` user connected to `/admin` Control Tower subscribed to STOMP `/topic/admin/control-tower`,
  - **When** a `DEVIATION`, `LONG_STOP`, `GPS_LOST` alert or driver incident arrives,
  - **Then** the alert/incident appears on the live Control Tower dashboard with `tripId`, `vehicleId`, and `metadata`, allowing the operator to log triage notes and update resolution status.
- **Technical Notes:**
  - **STOMP Topic:** `/topic/admin/control-tower` (Roles: `ADMIN_SUPER`, `ADMIN_OPS`, `ADMIN_SUPPORT`).
  - **DB Tables:** `tracking_alerts`, incident records (`M12`).

---

### `US-M12-03` — Flag Damaged/Short POD Remarks for Claims & Support Review
- **Story ID:** `US-M12-03`
- **Title & Priority:** Flag Damaged/Short POD Remarks for Claims & Support Review (`P2`) | **Story Points:** `3` | **Target Portal/App:** Customer Portal (`/customer`), Vehicle Owner Portal (`/owner`), Admin Portal (`/admin`)
- **User Story:** As a `CUSTOMER` or `ADMIN_SUPPORT`, I want trips delivered with `DAMAGED`, `SHORT`, `WET`, or `TAMPERED` POD remarks to automatically open an exception/incident record, so that cargo claims and escrow holds are handled fairly.
- **Acceptance Criteria:**
  - **Given** a driver submits `POST /api/v1/trips/{tripId}/pod` with `pods.remarks IN ('DAMAGED', 'SHORT', 'WET', 'TAMPERED')`,
  - **When** `TripDeliveredEvent` (`EVT-20`) is processed,
  - **Then** `M12-Incidents` automatically flags the trip/shipment for exception review by `ADMIN_SUPPORT` and pauses automatic escrow release until resolved.
- **Technical Notes:**
  - **DB Tables:** `pods` (`remarks`), `trips`, `shipments`.
  - **Integration:** Links `M10-Trip` -> `M12-Incidents` -> `M16-Claims` / `M14-Payments`.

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
- **Technical Notes:**
  - **Service:** Separate `Notification Service` (`M13`) consuming Kafka topics.
  - **Triggers:** `EVT-09`, `EVT-11`, `JOB-01` (`HoldReminderJob`).

---

### `US-M13-02` — Real-Time Trip Milestone, Geofence Arrival & Return-Load Alerts
- **Story ID:** `US-M13-02`
- **Title & Priority:** Real-Time Trip Milestone, Geofence Arrival & Return-Load Alerts (`P0 - MVP`) | **Story Points:** `3` | **Target Portal/App:** Notification Service (`M13`), Customer App, Owner App
- **User Story:** As a `CUSTOMER` or `OWNER`, I want instant notifications when the driver arrives at pickup/drop geofences, confirms pickup, completes POD, or triggers the return-load prompt, so that all parties stay informed without polling.
- **Acceptance Criteria:**
  - **Given** Kafka receives `TripCreatedEvent` (`EVT-16`), `PickupConfirmed` (`EVT-19`), `TripDeliveredEvent` (`EVT-20`), or `GEOFENCE_ENTER` from `M11-Tracking`,
  - **When** the `Notification Service` processes the event,
  - **Then** it sends milestone notifications to the `CUSTOMER` (including `/track/{token}` link on pickup) and sends the `AVAILABLE_FOR_RETURN_LOAD` prompt notification to the `OWNER` upon `EVT-20`.
- **Technical Notes:**
  - **Service:** `Notification Service` (`M13`) consuming Kafka events (`EVT-16`, `EVT-19`, `EVT-20`, `GEOFENCE_ENTER`).

---

### `US-M13-03` — Partner ERP Webhook Dispatch for `PARTNER_API` Tenants
- **Story ID:** `US-M13-03`
- **Title & Priority:** Partner ERP Webhook Dispatch for `PARTNER_API` Tenants (`P2`) | **Story Points:** `5` | **Target Portal/App:** Notification Service (`M13`), Partner REST API (`PARTNER_API`)
- **User Story:** As a `PARTNER_API` integrator, I want to receive signed webhook callbacks for booking status changes, trip milestones, and tracking alerts, so that our ERP stays synchronized in real time.
- **Acceptance Criteria:**
  - **Given** a booking or trip belongs to a `PARTNER_API` company with a registered webhook URL,
  - **When** `EVT-11`, `EVT-19`, `EVT-20`, or `tracking_alerts` events are consumed by the `Notification Service`,
  - **Then** it dispatches an HTTPS POST webhook signed with an HMAC header and retries with exponential backoff on `5xx` or timeout responses.
- **Technical Notes:**
  - **Service:** `Notification Service` (`M13`) webhook dispatcher.
  - **Security:** Scoped HMAC signature verification for `PARTNER_API` tenants.
