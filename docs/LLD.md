# Low-Level Design (LLD): TransTrack Goods Transport & Vehicle Booking Platform

## 1. Architecture & 100% Open-Source Stack

This LLD aligns 100% with **TransTrack's Backend Modulith Architecture (`M01`–`M25`)** while enforcing a **100% Open-Source infrastructure stack**:

| Layer | 100% Open-Source Technology | Role in TransTrack |
| :--- | :--- | :--- |
| **Frontend Web / Mobile** | **React + TypeScript + Vite + Leaflet / OpenStreetMap (OSM)** | Customer, Vehicle Owner, Business, Admin Control Tower, and Public Tracking UIs. |
| **Core Backend** | **Java 21 + Spring Boot 3.x + Spring Modulith** | Modular monolith (`com.transtrack.core.*`) covering `M01`–`M10` & `M12`–`M25` with `@ApplicationModule` boundaries. |
| **Tracking Microservice** | **Spring Boot 3.x + WebSocket STOMP (`M11`)** | Dedicated high-throughput GPS ingestion, geofencing, alerts, and STOMP broadcast (`<= 2s` latency). |
| **Routing & ETA** | **OSRM (Open Source Routing Machine) + OSM** | Route polyline, road distance, and ETA recalculation (replaces proprietary maps APIs). |
| **Relational + Geo + Time-Series** | **PostgreSQL 16 + PostGIS + TimescaleDB** | ACID transactions, `ST_DWithin` spatial search, and `location_pings` hypertable with 7-day compression. |
| **Cache & Live State** | **Redis 7** | Latest vehicle coordinates (`veh:{vehicleId}:loc`), ETA cache, and search result cache. |
| **Event Bus & Scheduler** | **Apache Kafka + Quartz Scheduler** | Domain events (`EVT-04`..`EVT-33`) and durable timers (`JOB-01`..`JOB-22`). |

### 1.1 TransTrack Backend Module Map (`M01`–`M25`)

| Group | Modules |
| :--- | :--- |
| **Identity & Fleet** | `M01-Identity`, `M02-Profile`, `M03-KYC`, `M04-Fleet`, `M05-MasterData` |
| **3-Layer Marketplace** | `M06-Listing`, `M07-LoadBoard`, `M08-Request`, `M09-ReturnLoad` |
| **Execution & Tracking** | `M10-Trip`, `M11-Tracking` (separate service), `M12-Incidents` |
| **Platform & Finance** | `M13-Notifications`, `M14-Payments`, `M15-Cancellation`, `M16-Claims`, `M17-Documents`, `M18-Pricing`, `M19-Trust`, `M20-Expenses`, `M21-Business`, `M22-Monetization`, `M23-Ratings`, `M24-Admin`, `M25-Reports` |

---

## 2. Database Design: ER Diagram & PostgreSQL / PostGIS / TimescaleDB Schemas

### 2.1 Entity-Relationship Diagram (ERD)

Standalone source: [lld_erd.mmd](file:///c:/Chari_Local/TrainingPPT/docs/diagrams/lld_erd.mmd)

```mermaid
erDiagram
    USERS {
        uuid id PK
        varchar phone UK "NOT NULL"
        varchar username UK "NULLABLE (Enrolled Staff/B2B/Owner)"
        varchar email UK "NULLABLE"
        varchar password_hash "NULLABLE (BCrypt)"
        boolean must_change_password "TRUE when Admin-created"
        timestamptz password_changed_at "NULLABLE"
        varchar totp_secret "NULLABLE"
        boolean mfa_enabled "DEFAULT FALSE"
        varchar full_name
        boolean is_active
        timestamptz created_at
    }

    USER_ROLES {
        uuid id PK
        uuid user_id FK
        varchar role "CUSTOMER | OWNER | DRIVER | BIZ_* | ADMIN_* | PARTNER_API"
        uuid company_id "NULLABLE"
        timestamptz granted_at
    }

    VEHICLES {
        uuid id PK
        uuid owner_id FK "-> users.id"
        uuid created_by_ops_id FK "-> users.id (ADMIN_OPS)"
        varchar registration_no UK
        varchar category_code
        varchar body_type_code
        integer capacity_kg
        numeric capacity_m3
        geography home_base_point "PostGIS Point(4326)"
        varchar status "UNAVAILABLE | AVAILABLE | LISTED | BOOKED | ON_TRIP | AVAILABLE_FOR_RETURN_LOAD | UNDER_MAINTENANCE | INACTIVE"
        boolean is_verified
        bigint version
        timestamptz updated_at
    }

    DRIVERS {
        uuid id PK
        uuid user_id FK,UK "NOT NULL -> users.id (1:1 Driver Profile)"
        varchar license_number UK
        date license_expiry "NOT NULL"
        varchar kyc_status "PENDING | APPROVED | REJECTED | SUSPENDED | EXPIRED"
        numeric rating
        bigint version
        timestamptz created_at
    }

    OWNER_DRIVER_RELATIONSHIPS {
        uuid id PK
        uuid owner_id FK "-> users.id"
        uuid driver_id FK "-> drivers.id"
        boolean is_self_driver
        varchar status "INVITED | ACTIVE | SUSPENDED | ENDED"
        timestamptz invited_at
        timestamptz accepted_at
        timestamptz ended_at
        bigint version
    }

    VEHICLE_DRIVER_LINKS {
        uuid id PK
        uuid vehicle_id FK
        uuid driver_id FK
        uuid owner_id FK "-> users.id"
        uuid relationship_id FK "-> owner_driver_relationships.id"
        varchar status "ACTIVE | ENDED"
        date from_date
        date to_date "NULLABLE"
        bigint version
    }

    LISTINGS {
        uuid id PK
        uuid owner_id FK "-> users.id"
        uuid vehicle_id FK
        uuid source_trip_id FK "NULLABLE for RETURN_LOAD"
        uuid driver_id FK "NULLABLE"
        varchar listing_type "REGULAR | RETURN_LOAD"
        varchar load_type "FTL | PTL"
        integer capacity_kg
        numeric capacity_m3
        integer remaining_kg
        numeric remaining_m3
        varchar price_model "PER_TRIP | PER_TON | PER_KM | PER_PACKAGE"
        numeric price_amount
        geography available_location "PostGIS Point(4326)"
        timestamptz available_from
        timestamptz available_until
        varchar status "DRAFT | PENDING_REVIEW | ACTIVE | PAUSED | BOOKED | EXPIRED | DELETED"
        bigint version
    }

    BOOKING_REQUESTS {
        uuid id PK
        uuid listing_id FK
        uuid customer_id FK "-> users.id"
        uuid company_id "NULLABLE"
        varchar request_type "BOOKING | RETURN_PICKUP"
        varchar booking_mode "INSTANT | SCHEDULED | RECURRING"
        geography pickup_point "PostGIS Point(4326)"
        integer qty_kg
        numeric qty_m3
        numeric offered_price
        varchar status "PENDING_APPROVAL | REQUESTED | ON_HOLD | ACCEPTED | REJECTED | CANCELLED | EXPIRED | AUTO_DECLINED"
        boolean hold_used
        timestamptz hold_expires_at
        timestamptz response_deadline
        bigint version
    }

    SHIPMENTS {
        uuid id PK
        uuid booking_request_id FK
        uuid customer_id FK
        varchar status "CREATED | IN_PROGRESS | DELIVERED | COMPLETED | CANCELLED"
        timestamptz created_at
    }

    TRIPS {
        uuid id PK
        uuid shipment_id FK
        uuid vehicle_id FK
        uuid driver_id FK
        integer leg_no
        varchar pickup_otp_hash
        varchar delivery_otp_hash
        varchar status "CREATED | DRIVER_ASSIGNED | EN_ROUTE_TO_PICKUP | ARRIVED_AT_PICKUP | PICKED_UP | IN_TRANSIT | ARRIVED_AT_DROP | DELIVERED | COMPLETED"
        timestamptz started_at
        timestamptz delivered_at
    }

    PODS {
        uuid id PK
        uuid trip_id FK,UK
        varchar receiver_name
        varchar signature_url
        varchar remarks "OK | DAMAGED | SHORT | WET | TAMPERED"
        geography pod_location "PostGIS Point(4326)"
        timestamptz captured_at
    }

    LOCATION_PINGS {
        timestamptz ts PK "TimescaleDB Hypertable"
        uuid trip_id FK
        uuid vehicle_id FK
        double lat
        double lng
        numeric speed_kmh
        numeric heading_deg
        boolean is_mock
        varchar source "DRIVER_APP | TELEMATICS"
        integer battery
    }

    GEOFENCES {
        uuid id PK
        uuid trip_id FK
        varchar fence_type "PICKUP | DROP"
        geography center_point "PostGIS Point(4326)"
        integer radius_m
    }

    TRACKING_ALERTS {
        uuid id PK
        uuid trip_id FK
        uuid vehicle_id FK
        varchar alert_type "DEVIATION | LONG_STOP | OVERSPEED | GPS_LOST | GEOFENCE_ENTER | GEOFENCE_EXIT"
        jsonb metadata
        timestamptz created_at
    }

    USERS ||--o{ USER_ROLES : "has roles"
    USERS ||--o{ VEHICLES : "owns"
    USERS ||--o| DRIVERS : "has driver profile"
    USERS ||--o{ OWNER_DRIVER_RELATIONSHIPS : "owner contracts"
    DRIVERS ||--o{ OWNER_DRIVER_RELATIONSHIPS : "works with owners"
    OWNER_DRIVER_RELATIONSHIPS ||--o{ VEHICLE_DRIVER_LINKS : "authorizes assignment"
    USERS ||--o{ LISTINGS : "publishes"
    USERS ||--o{ BOOKING_REQUESTS : "requests"
    VEHICLES ||--o{ VEHICLE_DRIVER_LINKS : "assigned to"
    DRIVERS ||--o{ VEHICLE_DRIVER_LINKS : "operates"
    VEHICLES ||--o{ LISTINGS : "listed in"
    LISTINGS ||--o{ BOOKING_REQUESTS : "receives"
    BOOKING_REQUESTS ||--o| SHIPMENTS : "creates"
    SHIPMENTS ||--o{ TRIPS : "executes legs"
    VEHICLES ||--o{ TRIPS : "fulfills"
    DRIVERS ||--o{ TRIPS : "drives"
    TRIPS ||--o| PODS : "confirmed by"
    TRIPS ||--o{ LOCATION_PINGS : "streams"
    TRIPS ||--o{ GEOFENCES : "monitored by"
    TRIPS ||--o{ TRACKING_ALERTS : "raises"
```

### 2.2 PostgreSQL 16 + PostGIS + TimescaleDB DDL

```sql
CREATE EXTENSION IF NOT EXISTS "pgcrypto";
CREATE EXTENSION IF NOT EXISTS "postgis";
CREATE EXTENSION IF NOT EXISTS "timescaledb";

-- M01 Identity: Phone-first + Admin-enrolled credential users & multi-role assignments
CREATE TABLE users (
    id                   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    phone                VARCHAR(20)  NOT NULL UNIQUE,
    username             VARCHAR(80)  UNIQUE,
    email                VARCHAR(255) UNIQUE,
    password_hash        VARCHAR(255),
    must_change_password BOOLEAN      NOT NULL DEFAULT FALSE,
    password_changed_at  TIMESTAMPTZ,
    totp_secret          VARCHAR(128),
    mfa_enabled          BOOLEAN      NOT NULL DEFAULT FALSE,
    full_name            VARCHAR(120) NOT NULL,
    is_active            BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at           TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE TABLE user_roles (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    role        VARCHAR(30) NOT NULL, -- CUSTOMER, OWNER, DRIVER, BIZ_*, ADMIN_*, PARTNER_API
    company_id  UUID,
    granted_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (user_id, role, company_id)
);

-- M04 Fleet: Driver Profile (1:1 with users; decoupled from single owner to allow multi-owner relationships)
CREATE TABLE drivers (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id        UUID         NOT NULL UNIQUE REFERENCES users(id) ON DELETE CASCADE,
    license_number VARCHAR(50)  NOT NULL UNIQUE,
    license_expiry DATE         NOT NULL,
    kyc_status     VARCHAR(20)  NOT NULL DEFAULT 'PENDING' CHECK (kyc_status IN (
        'PENDING', 'APPROVED', 'VERIFIED', 'REJECTED', 'SUSPENDED', 'EXPIRED'
    )),
    rating         NUMERIC(3,2) NOT NULL DEFAULT 5.00,
    version        BIGINT       NOT NULL DEFAULT 0,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

-- M04 Fleet: Consent-gated Owner-Driver Relationship (M:N)
CREATE TABLE owner_driver_relationships (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    owner_id       UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    driver_id      UUID        NOT NULL REFERENCES drivers(id) ON DELETE CASCADE,
    is_self_driver BOOLEAN     NOT NULL DEFAULT FALSE,
    status         VARCHAR(20) NOT NULL DEFAULT 'INVITED' CHECK (status IN ('INVITED', 'ACTIVE', 'SUSPENDED', 'ENDED')),
    invited_at     TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    accepted_at    TIMESTAMPTZ,
    ended_at       TIMESTAMPTZ,
    version        BIGINT      NOT NULL DEFAULT 0,
    UNIQUE (owner_id, driver_id)
);

-- M04 Fleet: Vehicles (onboarded by ADMIN_OPS with MinIO compliance docs; default UNAVAILABLE)
CREATE TABLE vehicles (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    owner_id          UUID         NOT NULL REFERENCES users(id),
    created_by_ops_id UUID         REFERENCES users(id),
    registration_no   VARCHAR(30)  NOT NULL UNIQUE,
    category_code     VARCHAR(40)  NOT NULL,
    body_type_code    VARCHAR(40)  NOT NULL,
    capacity_kg       INTEGER      NOT NULL CHECK (capacity_kg > 0),
    capacity_m3       NUMERIC(8,2) NOT NULL CHECK (capacity_m3 > 0),
    home_base_point   GEOGRAPHY(Point, 4326) NOT NULL,
    status            VARCHAR(35)  NOT NULL DEFAULT 'UNAVAILABLE' CHECK (status IN (
        'UNAVAILABLE', 'AVAILABLE', 'LISTED', 'BOOKED', 'ON_TRIP',
        'AVAILABLE_FOR_RETURN_LOAD', 'UNDER_MAINTENANCE', 'INACTIVE'
    )),
    is_verified       BOOLEAN      NOT NULL DEFAULT TRUE,
    version           BIGINT       NOT NULL DEFAULT 0,
    updated_at        TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

-- M04 Fleet: Vehicle-Driver Assignment (concurrency-guarded via partial UNIQUE indexes)
CREATE TABLE vehicle_driver_links (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    vehicle_id      UUID        NOT NULL REFERENCES vehicles(id) ON DELETE CASCADE,
    driver_id       UUID        NOT NULL REFERENCES drivers(id) ON DELETE CASCADE,
    owner_id        UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    relationship_id UUID        NOT NULL REFERENCES owner_driver_relationships(id),
    status          VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'ENDED')),
    from_date       DATE        NOT NULL,
    to_date         DATE,
    version         BIGINT      NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX ux_vehicle_driver_links_active_vehicle ON vehicle_driver_links (vehicle_id) WHERE status = 'ACTIVE';
CREATE UNIQUE INDEX ux_vehicle_driver_links_active_driver ON vehicle_driver_links (driver_id) WHERE status = 'ACTIVE';

-- M06 Listing: Layer 1 of Marketplace (FTL / PTL & Return-Load)
CREATE TABLE listings (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    owner_id           UUID          NOT NULL REFERENCES users(id),
    vehicle_id         UUID          NOT NULL REFERENCES vehicles(id),
    source_trip_id     UUID,         -- Populated when listing_type = 'RETURN_LOAD' (M09)
    driver_id          UUID          REFERENCES drivers(id),
    listing_type       VARCHAR(20)   NOT NULL DEFAULT 'REGULAR' CHECK (listing_type IN ('REGULAR', 'RETURN_LOAD')),
    load_type          VARCHAR(10)   NOT NULL CHECK (load_type IN ('FTL', 'PTL')),
    capacity_kg        INTEGER       NOT NULL,
    capacity_m3        NUMERIC(8,2)  NOT NULL,
    remaining_kg       INTEGER       NOT NULL CHECK (remaining_kg >= 0),
    remaining_m3       NUMERIC(8,2)  NOT NULL CHECK (remaining_m3 >= 0),
    price_model        VARCHAR(20)   NOT NULL CHECK (price_model IN ('PER_TRIP', 'PER_TON', 'PER_KM', 'PER_PACKAGE')),
    price_amount       NUMERIC(12,2) NOT NULL CHECK (price_amount >= 0),
    available_location GEOGRAPHY(Point, 4326) NOT NULL,
    available_from     TIMESTAMPTZ   NOT NULL,
    available_until    TIMESTAMPTZ   NOT NULL,
    status             VARCHAR(25)   NOT NULL DEFAULT 'DRAFT' CHECK (status IN (
        'DRAFT', 'PENDING_REVIEW', 'ACTIVE', 'PAUSED', 'BOOKED', 'EXPIRED', 'DELETED'
    )),
    version            BIGINT        NOT NULL DEFAULT 0
);
CREATE INDEX idx_listings_geo_active ON listings USING GIST (available_location) WHERE status = 'ACTIVE';

-- M08 Request: Layer 2 of Marketplace (Hold, Expiry, Optimistic Lock)
CREATE TABLE booking_requests (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    listing_id        UUID          NOT NULL REFERENCES listings(id),
    customer_id       UUID          NOT NULL REFERENCES users(id),
    company_id        UUID,
    request_type      VARCHAR(20)   NOT NULL DEFAULT 'BOOKING' CHECK (request_type IN ('BOOKING', 'RETURN_PICKUP')),
    booking_mode      VARCHAR(20)   NOT NULL DEFAULT 'INSTANT' CHECK (booking_mode IN ('INSTANT', 'SCHEDULED', 'RECURRING')),
    pickup_point      GEOGRAPHY(Point, 4326) NOT NULL,
    qty_kg            INTEGER       NOT NULL CHECK (qty_kg > 0),
    qty_m3            NUMERIC(8,2)  NOT NULL CHECK (qty_m3 > 0),
    offered_price     NUMERIC(12,2) NOT NULL,
    status            VARCHAR(25)   NOT NULL DEFAULT 'REQUESTED' CHECK (status IN (
        'PENDING_APPROVAL', 'REQUESTED', 'ON_HOLD', 'ACCEPTED',
        'REJECTED', 'CANCELLED', 'EXPIRED', 'AUTO_DECLINED'
    )),
    hold_used         BOOLEAN       NOT NULL DEFAULT FALSE,
    hold_expires_at   TIMESTAMPTZ,
    response_deadline TIMESTAMPTZ   NOT NULL,
    version           BIGINT        NOT NULL DEFAULT 0
);

-- M10 Trip Execution: Layer 3 (Shipments, Multi-leg Trips, PODs)
CREATE TABLE shipments (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    booking_request_id UUID        NOT NULL REFERENCES booking_requests(id),
    customer_id        UUID        NOT NULL REFERENCES users(id),
    status             VARCHAR(25) NOT NULL DEFAULT 'CREATED',
    created_at         TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE trips (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    shipment_id       UUID        NOT NULL REFERENCES shipments(id),
    vehicle_id        UUID        NOT NULL REFERENCES vehicles(id),
    driver_id         UUID        REFERENCES drivers(id),
    leg_no            INTEGER     NOT NULL DEFAULT 1,
    pickup_otp_hash   VARCHAR(128) NOT NULL,
    delivery_otp_hash VARCHAR(128) NOT NULL,
    status            VARCHAR(30) NOT NULL DEFAULT 'CREATED' CHECK (status IN (
        'CREATED', 'DRIVER_ASSIGNED', 'EN_ROUTE_TO_PICKUP', 'ARRIVED_AT_PICKUP',
        'PICKED_UP', 'IN_TRANSIT', 'ARRIVED_AT_DROP', 'DELIVERED', 'COMPLETED'
    )),
    started_at        TIMESTAMPTZ,
    delivered_at      TIMESTAMPTZ
);

CREATE TABLE pods (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    trip_id       UUID        NOT NULL UNIQUE REFERENCES trips(id),
    receiver_name VARCHAR(120) NOT NULL,
    signature_url VARCHAR(500) NOT NULL,
    remarks       VARCHAR(20) NOT NULL CHECK (remarks IN ('OK', 'DAMAGED', 'SHORT', 'WET', 'TAMPERED')),
    pod_location  GEOGRAPHY(Point, 4326) NOT NULL,
    captured_at   TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- M11 Tracking: TimescaleDB Hypertable + Geofences + Alerts
CREATE TABLE location_pings (
    ts          TIMESTAMPTZ      NOT NULL,
    trip_id     UUID             NOT NULL REFERENCES trips(id),
    vehicle_id  UUID             NOT NULL REFERENCES vehicles(id),
    lat         DOUBLE PRECISION NOT NULL,
    lng         DOUBLE PRECISION NOT NULL,
    speed_kmh   NUMERIC(5,2)     NOT NULL DEFAULT 0,
    heading_deg NUMERIC(5,2)     NOT NULL DEFAULT 0,
    is_mock     BOOLEAN          NOT NULL DEFAULT FALSE,
    source      VARCHAR(20)      NOT NULL CHECK (source IN ('DRIVER_APP', 'TELEMATICS')),
    battery     INTEGER,
    PRIMARY KEY (ts, trip_id)
);
SELECT create_hypertable('location_pings', 'ts');

CREATE TABLE geofences (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    trip_id      UUID        NOT NULL REFERENCES trips(id),
    fence_type   VARCHAR(10) NOT NULL CHECK (fence_type IN ('PICKUP', 'DROP')),
    center_point GEOGRAPHY(Point, 4326) NOT NULL,
    radius_m     INTEGER     NOT NULL DEFAULT 200
);

CREATE TABLE tracking_alerts (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    trip_id    UUID        NOT NULL REFERENCES trips(id),
    vehicle_id UUID        NOT NULL REFERENCES vehicles(id),
    alert_type VARCHAR(25) NOT NULL CHECK (alert_type IN (
        'DEVIATION', 'LONG_STOP', 'OVERSPEED', 'GPS_LOST', 'GEOFENCE_ENTER', 'GEOFENCE_EXIT'
    )),
    metadata   JSONB       NOT NULL DEFAULT '{}'::jsonb,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
```

### 2.3 Redis Keyspace

| Key Pattern | Purpose |
| :--- | :--- |
| `veh:{vehicleId}:loc` | Latest GPS coordinate `{ts, lat, lng, speed, heading}` updated only when incoming `ts` is newer than stored `ts`. |
| `trip:{tripId}:eta` | Cached OSRM ETA recalculated every 2 minutes or on route deviation. |

---

## 3. Sequence Workflow Diagram (Listing -> Request -> Tracking -> Return-Load)

Standalone source: [lld_sequence.mmd](file:///c:/Chari_Local/TrainingPPT/docs/diagrams/lld_sequence.mmd)

```mermaid
sequenceDiagram
    autonumber
    actor Owner as Vehicle Owner (Web)
    actor Customer as Customer (React + Leaflet)
    actor Driver as Driver App (Mobile)
    participant API as Spring Boot Modulith (M01-M10)
    participant Quartz as Quartz Scheduler
    participant Track as M11 Tracking Service
    participant PG as PostgreSQL + PostGIS + TimescaleDB
    participant Redis as Redis (Live Loc + Cache)
    participant Kafka as Apache Kafka
    participant OSRM as OSRM Routing Engine

    %% 1. Owner Creates Listing (M06)
    rect rgb(248, 249, 250)
        Note over Owner, PG: Phase 1: Owner Publishes Vehicle Listing (M06)
        Owner->>API: POST /api/v1/listings {vehicleId, loadType: FTL, capacity_kg, price}
        API->>PG: INSERT INTO listings (status='ACTIVE', remaining_kg=capacity_kg)
        API->>PG: UPDATE vehicles SET status='LISTED'
        API->>Kafka: Publish ListingPublishedEvent (EVT-05)
        API-->>Owner: 201 Created (listingId, status='ACTIVE')
    end

    %% 2. Customer Searches & Sends Booking Request (M06, M08)
    rect rgb(235, 245, 255)
        Note over Customer, OSRM: Phase 2: PostGIS Search, OSRM Quote & Booking Request (M06, M08)
        Customer->>API: GET /api/v1/listings/search?lat=...&lng=...&qty_kg=500
        API->>PG: PostGIS ST_DWithin + remaining_kg >= 500 + status='ACTIVE'
        API->>OSRM: GET /route/v1/driving/{pickup};{drop}
        OSRM-->>API: distance_km, duration_min
        API-->>Customer: 200 OK (matching listings + OSRM distance)

        Customer->>API: POST /api/v1/listings/{id}/requests {qty_kg, offered_price, booking_mode}
        API->>PG: INSERT INTO booking_requests (status='REQUESTED', response_deadline=now+CFG01)
        API->>Quartz: Schedule ResponseWindowExpiryJob (JOB-03)
        API->>Kafka: Publish RequestCreatedEvent (EVT-09)
        API-->>Customer: 201 Created (requestId, status='REQUESTED')
    end

    %% 3. Owner Hold (30m) & Atomic Accept (M08, M10)
    rect rgb(255, 243, 230)
        Note over Owner, PG: Phase 3: Optional 30-Min Hold & Atomic Accept with FOR UPDATE + @Version (M08, M10)
        opt Owner Needs Time ("Will Be Back Soon")
            Owner->>API: POST /api/v1/requests/{id}/hold
            API->>PG: UPDATE booking_requests SET status='ON_HOLD', hold_used=true, hold_expires_at=now+30m
            API->>Quartz: Cancel JOB-03, Schedule HoldReminderJob (JOB-01) & HoldExpiryJob (JOB-02)
            API-->>Owner: 200 OK (ON_HOLD until +30m)
        end

        Owner->>API: POST /api/v1/requests/{id}/accept {driverId}
        API->>PG: BEGIN TRANSACTION
        API->>PG: SELECT * FROM booking_requests WHERE id=? FOR UPDATE
        API->>PG: SELECT * FROM listings WHERE id=? FOR UPDATE (checks @Version)
        alt Concurrent Modification / Insufficient Remaining Capacity
            API->>PG: ROLLBACK
            API-->>Owner: 409 Conflict (OptimisticLockingFailure / ERR-REQ-INVALID_STATE)
        else Valid State (REQUESTED or ON_HOLD)
            API->>PG: UPDATE booking_requests SET status='ACCEPTED'
            API->>PG: FTL -> remaining_kg=0, listings.status='BOOKED', auto-decline competing requests
            API->>PG: UPDATE vehicles SET status='BOOKED'
            API->>PG: INSERT shipments + trips (status='DRIVER_ASSIGNED', pickup_otp_hash, delivery_otp_hash)
            API->>PG: COMMIT
            API->>Quartz: Cancel JOB-01/02/03, Schedule DriverAssignmentAckTimeoutJob (JOB-20)
            API->>Kafka: Publish RequestAcceptedEvent (EVT-11) & TripCreatedEvent (EVT-16)
            API-->>Owner: 200 OK (tripId, status='DRIVER_ASSIGNED')
        end
    end

    %% 4. Driver Batch GPS Pings -> Redis + Kafka + TimescaleDB + STOMP (M11)
    rect rgb(232, 248, 240)
        Note over Customer, Track: Phase 4: Real-Time GPS Tracking via REST Batch + STOMP (M11, <= 2s)
        Driver->>API: POST /api/v1/trips/{tripId}/pickup/confirm (Pickup OTP + Photos)
        API->>PG: UPDATE trips SET status='PICKED_UP' -> 'IN_TRANSIT' & vehicles SET status='ON_TRIP'

        loop Every 2-5s while IN_TRANSIT
            Driver->>Track: POST /api/v1/tracking/trips/{tripId}/pings [{ts, lat, lng, speed, isMock, battery}]
            Track->>Redis: SET veh:{vehicleId}:loc (latest point)
            Track->>Kafka: Publish LocationUpdatedEvent (EVT-30)
            Track-->>Customer: STOMP /topic/trip/{tripId}/location -> Animate Leaflet Marker (<= 2s)
            Track-->>Owner: STOMP /topic/fleet/{ownerId} -> Update Fleet Map
            Track--)PG: Batch INSERT INTO location_pings (TimescaleDB Hypertable)
        end
    end

    %% 5. Delivery OTP + POD + Return-Load Prompt (M10, M09)
    rect rgb(245, 238, 255)
        Note over Owner, PG: Phase 5: Delivery OTP, POD & Return-Load Auto-Prompt (M10, M09)
        Driver->>API: POST /api/v1/trips/{tripId}/pod {deliveryOtp, receiverName, signatureUrl, remarks}
        API->>PG: Verify delivery_otp_hash + INSERT INTO pods
        API->>PG: UPDATE trips SET status='DELIVERED' & vehicles SET status='AVAILABLE_FOR_RETURN_LOAD'
        API->>Kafka: Publish TripDeliveredEvent (EVT-20)
        API-->>Driver: 200 OK (DELIVERED)

        API-->>Owner: Push Prompt: Publish Return Load from Drop Location?
        Owner->>API: POST /api/v1/trips/{tripId}/return-load {answer: YES, price_amount}
        alt answer == YES
            API->>PG: INSERT INTO listings (listing_type='RETURN_LOAD', source_trip_id=tripId, status='ACTIVE')
            API->>PG: UPDATE vehicles SET status='LISTED'
            API-->>Owner: 201 Created (Return-Load Listing ACTIVE)
        else answer == NO
            API->>PG: UPDATE vehicles SET status='AVAILABLE'
            API-->>Owner: 200 OK (Vehicle AVAILABLE)
        end
    end
```

---

## 4. State Workflow Diagrams (`M04`, `M06`, `M08`, `M10`)

Standalone source: [lld_state_workflow.mmd](file:///c:/Chari_Local/TrainingPPT/docs/diagrams/lld_state_workflow.mmd)

```mermaid
stateDiagram-v2
    direction TB

    state "1. Vehicle Lifecycle (M04)" as VehicleSM {
        [*] --> AVAILABLE : Verified Vehicle Added
        AVAILABLE --> LISTED : M06 ListingPublished (EVT-05)
        AVAILABLE --> UNDER_MAINTENANCE : Manual Maintenance
        UNDER_MAINTENANCE --> AVAILABLE : Maintenance Complete
        AVAILABLE --> INACTIVE : Deactivated by Owner
        INACTIVE --> AVAILABLE : Reactivated

        LISTED --> BOOKED : M08 RequestAccepted FTL (EVT-11)
        LISTED --> AVAILABLE : Listing Paused / Expired (EVT-06)
        BOOKED --> ON_TRIP : M10 PickupConfirmed (EVT-19)
        ON_TRIP --> AVAILABLE_FOR_RETURN_LOAD : M10 TripDelivered (EVT-20)

        AVAILABLE_FOR_RETURN_LOAD --> LISTED : M09 Return-Load Published
        AVAILABLE_FOR_RETURN_LOAD --> AVAILABLE : M09 Return-Load Declined / Completed
    }

    state "2. Listing Lifecycle (M06)" as ListingSM {
        [*] --> L_DRAFT : Create Draft
        L_DRAFT : DRAFT
        L_DRAFT --> L_PENDING_REVIEW : First Listing / Flagged
        L_DRAFT --> L_ACTIVE : Publish Verified
        L_PENDING_REVIEW : PENDING_REVIEW
        L_PENDING_REVIEW --> L_ACTIVE : Admin Approved
        L_ACTIVE : ACTIVE
        L_ACTIVE --> L_PAUSED : Owner Pauses
        L_PAUSED : PAUSED
        L_PAUSED --> L_ACTIVE : Owner Resumes
        L_ACTIVE --> L_BOOKED : FTL Accepted (remaining_kg = 0)
        L_ACTIVE --> L_EXPIRED : JOB-04 ListingExpiryJob
        L_BOOKED : BOOKED
        L_EXPIRED : EXPIRED
        L_BOOKED --> [*]
        L_EXPIRED --> [*]
    }

    state "3. Booking Request Lifecycle (M08)" as RequestSM {
        [*] --> R_PENDING_APPROVAL : Business Amount > Limit
        [*] --> R_REQUESTED : Standard Request Created
        R_PENDING_APPROVAL : PENDING_APPROVAL
        R_PENDING_APPROVAL --> R_REQUESTED : BIZ Approver Approves

        R_REQUESTED : REQUESTED
        R_REQUESTED --> R_ON_HOLD : Owner "Will Be Back Soon" (30m, hold_used=false)
        R_ON_HOLD : ON_HOLD

        R_REQUESTED --> R_ACCEPTED : Owner Accepts (FOR UPDATE)
        R_ON_HOLD --> R_ACCEPTED : Owner Accepts (FOR UPDATE)
        R_REQUESTED --> R_REJECTED : Owner Rejects
        R_ON_HOLD --> R_REJECTED : Owner Rejects
        R_REQUESTED --> R_EXPIRED : JOB-03 ResponseWindowExpiryJob
        R_ON_HOLD --> R_EXPIRED : JOB-02 HoldExpiryJob
        R_REQUESTED --> R_AUTO_DECLINED : FTL Accepted for Competing Request
        R_ON_HOLD --> R_AUTO_DECLINED : FTL Accepted for Competing Request

        R_ACCEPTED : ACCEPTED
        R_REJECTED : REJECTED
        R_EXPIRED : EXPIRED
        R_AUTO_DECLINED : AUTO_DECLINED
        R_ACCEPTED --> [*]
        R_REJECTED --> [*]
        R_EXPIRED --> [*]
        R_AUTO_DECLINED --> [*]
    }

    state "4. Trip Execution Lifecycle (M10)" as TripSM {
        [*] --> T_CREATED : RequestAccepted (EVT-11)
        T_CREATED : CREATED
        T_CREATED --> T_DRIVER_ASSIGNED : Driver Assigned
        T_DRIVER_ASSIGNED : DRIVER_ASSIGNED
        T_DRIVER_ASSIGNED --> T_EN_ROUTE_TO_PICKUP : Driver Starts Trip
        T_EN_ROUTE_TO_PICKUP : EN_ROUTE_TO_PICKUP
        T_EN_ROUTE_TO_PICKUP --> T_ARRIVED_AT_PICKUP : Geofence <= 200m
        T_ARRIVED_AT_PICKUP : ARRIVED_AT_PICKUP
        T_ARRIVED_AT_PICKUP --> T_PICKED_UP : Pickup OTP + Photos
        T_PICKED_UP : PICKED_UP
        T_PICKED_UP --> T_IN_TRANSIT : Tracking Active (M11)
        T_IN_TRANSIT : IN_TRANSIT
        T_IN_TRANSIT --> T_ARRIVED_AT_DROP : Geofence <= 200m
        T_ARRIVED_AT_DROP : ARRIVED_AT_DROP
        T_ARRIVED_AT_DROP --> T_DELIVERED : Delivery OTP + POD
        T_DELIVERED : DELIVERED
        T_DELIVERED --> T_COMPLETED : Escrow Settled
        T_COMPLETED : COMPLETED
        T_COMPLETED --> [*]
    }
```

---

## 5. REST API & WebSocket STOMP Contracts

| Module | Method & Path | Roles | Purpose & Key Status Codes |
| :--- | :--- | :--- | :--- |
| **M01** | `POST /api/v1/auth/otp/send` | Public | Send OTP to `phone` (`REGISTER` / `LOGIN`). `200`, `429` |
| **M01** | `POST /api/v1/auth/register` | Public | Complete phone-first Customer registration + assign `CUSTOMER` in `user_roles`. `201`, `409` |
| **M01** | `POST /api/v1/auth/login/credentials` | Public | Unified Username & Password login on Customer Login (`/`) for Admin-enrolled users -> verifies DB credentials (+ TOTP if `mfa_enabled`), resolves `user_roles`, and returns `{ accessToken, roles, redirectUrl, mustChangePassword }` for instant HTML portal navigation. `200`, `401`, `403` |
| **M01** | `POST /api/v1/auth/password/change` | Authenticated | Self-service Change Password (`currentPassword` -> BCrypt `newPassword`); clears `must_change_password = FALSE` and stamps `password_changed_at = NOW()`. `200`, `400`, `401` |
| **M04** | `POST /api/v1/vehicles` | `OWNER` | Register vehicle (`home_base_point`, capacity). `201`, `409` |
| **M04** | `POST /api/v1/drivers` | `OWNER` | Invite driver by `phone` & create `vehicle_driver_links`. `201`, `409` |
| **M06** | `POST /api/v1/listings` | `OWNER` | Publish `REGULAR` or `RETURN_LOAD` listing (`FTL`/`PTL`). `201`, `422` |
| **M06** | `GET /api/v1/listings/search` | `CUSTOMER`, `BIZ_*` | PostGIS `ST_DWithin` + `remaining_kg >= qty_kg` + OSRM distance. `200` |
| **M08** | `POST /api/v1/listings/{id}/requests` | `CUSTOMER`, `BIZ_*` | Submit booking request (`INSTANT`/`SCHEDULED`/`RECURRING`). `201`, `422` |
| **M08** | `POST /api/v1/requests/{id}/hold` | `OWNER` | Place request `ON_HOLD` for 30 min (`hold_used` must be `false`). `200`, `409` |
| **M08** | `POST /api/v1/requests/{id}/accept` | `OWNER` | Atomic `FOR UPDATE` + `@Version` accept; creates Shipment + Trip. `200`, `409` |
| **M10** | `POST /api/v1/trips/{tripId}/pickup/confirm` | `DRIVER` | Verify 6-digit Pickup OTP + goods photos -> `PICKED_UP`. `200`, `400`, `409` |
| **M10** | `POST /api/v1/trips/{tripId}/pod` | `DRIVER` | Verify Delivery OTP + signature + remarks -> `DELIVERED`. `200`, `400`, `409` |
| **M09** | `POST /api/v1/trips/{tripId}/return-load` | `OWNER` | Answer return-load prompt (`YES` creates `RETURN_LOAD` listing). `201`/`200` |
| **M11** | `POST /api/v1/tracking/trips/{tripId}/pings` | `DRIVER` | Batch ingest 1–500 GPS points `{ts, lat, lng, speed, isMock, battery}`. `202`, `409` |

### 5.1 WebSocket STOMP Topics (`M11`)

| STOMP Destination | Subscribers | Payload & SLA |
| :--- | :--- | :--- |
| `/topic/trip/{tripId}/location` | Customer, Owner, Public Share Page | `{tripId, vehicleId, lat, lng, speedKmh, headingDeg, etaMin, ts}` (`<= 2s` latency) |
| `/topic/fleet/{ownerId}` | Vehicle Owner Fleet Map | `{vehicleId, status, lat, lng, tripId, ts}` |
| `/topic/admin/control-tower` | `ADMIN_*` Control Tower | Live fleet + `TRACKING_ALERTS` (`DEVIATION`, `LONG_STOP`, `GPS_LOST`) |

---

## 6. Spring Boot Modulith & Service Interfaces (`M01`–`M11`)

```text
com.transtrack.core/                    # Spring Boot 3.x + Spring Modulith
├── identity/     (M01)                 # AuthController, OtpService, JwtTokenProvider
├── fleet/        (M04)                 # FleetController, CreateVehicleUseCase, LinkDriverUseCase
├── listing/      (M06)                 # ListingController, SearchListingsUseCase, ListingExpiryJob (JOB-04)
├── request/      (M08)                 # BookingRequestController, AcceptRequestUseCase, HoldRequestUseCase
├── returnload/   (M09)                 # ReturnLoadController, AnswerReturnLoadUseCase
└── trip/         (M10)                 # TripController, ConfirmPickupUseCase, SubmitPodUseCase

com.transtrack.tracking/                # M11 Separate Spring Boot Tracking Service
├── api/TrackingController.java         # POST /api/v1/tracking/trips/{tripId}/pings
├── application/IngestPingsUseCase.java # Filter accuracy > 100m, update Redis veh:{id}:loc, emit STOMP & Kafka
└── domain/                             # GeofenceService (200m), AlertEngine, OsrmEtaCalculator
```

### 6.1 Key Use-Case Signatures

```java
// M08: com.transtrack.core.request.application.AcceptRequestUseCase
@Transactional
public TripResponse acceptRequest(UUID requestId, UUID ownerId, AcceptRequestCommand cmd) {
    // 1. SELECT ... FROM booking_requests WHERE id = :requestId FOR UPDATE
    // 2. SELECT ... FROM listings WHERE id = :listingId FOR UPDATE (JPA @Version checked on flush)
    // 3. Validate status in (REQUESTED, ON_HOLD) and listing.remainingKg >= request.qtyKg
    // 4. If FTL: listing.remainingKg = 0, listing.status = BOOKED, auto-decline competing requests
    //    If PTL: listing.remainingKg -= request.qtyKg (stays ACTIVE if > 0)
    // 5. Cancel Quartz JOB-01/02/03; create Shipment + Trip (M10); publish EVT-11
}

// M11: com.transtrack.tracking.application.IngestPingsUseCase
public PingBatchResponse ingestPings(UUID tripId, UUID driverId, List<PingPointDto> points) {
    // 1. Reject if trip not active (ERR-TRK-TRIP_NOT_ACTIVE) or accuracy > 100m
    // 2. Update Redis `veh:{vehicleId}:loc` only if newest ts > cached ts
    // 3. Broadcast to STOMP `/topic/trip/{tripId}/location` & `/topic/fleet/{ownerId}` (<= 2s)
    // 4. Publish EVT-30 to Kafka & batch-insert into TimescaleDB `location_pings`
}
```

---

## 7. Validation, Error Handling & Observability

- **Concurrency & Idempotency:** Mutating endpoints (`POST /listings`, `POST /requests`, `POST /requests/{id}/accept`) require `Idempotency-Key` header; `listings` and `booking_requests` use `SELECT ... FOR UPDATE` + `@Version` (`OptimisticLockingFailureException` -> `409 Conflict`).
- **Domain Error Codes:** Standardized JSON error envelope `{ "code": "ERR-REQ-INVALID_STATE", "message": "...", "traceId": "..." }` for `ERR-LST-VEHICLE_NOT_VERIFIED`, `ERR-REQ-HOLD_USED`, `ERR-TRP-NOT_IN_GEOFENCE`, `ERR-TRP-OTP_INVALID`, `ERR-TRK-TRIP_NOT_ACTIVE`.
- **Observability:** Structured JSON logs with `traceId`, `tripId`, `vehicleId`; alerts raised if `location_pings` ingest-to-STOMP latency exceeds `1500ms` (protecting the `<= 2s` SLA).
