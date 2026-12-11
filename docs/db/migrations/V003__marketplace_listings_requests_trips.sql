-- ============================================================================
-- Migration: V003__marketplace_listings_requests_trips.sql
-- Module:    M06-Listing, M08-Request, M09-ReturnLoad, M10-Trip
-- Purpose:   Create 3-layer marketplace tables (listings, listing_materials,
--            listing_routes, booking_requests, shipments, trips, trip_events,
--            pods) with optimistic locking @Version columns and indexes.
-- ============================================================================

BEGIN;

-- M06 Listing: Layer 1 of Marketplace (FTL / PTL & Return-Load)
CREATE TABLE listings (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    owner_id           UUID          NOT NULL REFERENCES users(id),
    vehicle_id         UUID          NOT NULL REFERENCES vehicles(id),
    source_trip_id     UUID,         -- Populated when listing_type = 'RETURN_LOAD' (M09)
    driver_id          UUID          REFERENCES drivers(id),
    listing_type       VARCHAR(20)   NOT NULL DEFAULT 'REGULAR' CHECK (listing_type IN ('REGULAR', 'RETURN_LOAD')),
    load_type          VARCHAR(10)   NOT NULL CHECK (load_type IN ('FTL', 'PTL')),
    capacity_kg        INTEGER       NOT NULL CHECK (capacity_kg > 0),
    capacity_m3        NUMERIC(8,2)  NOT NULL CHECK (capacity_m3 > 0),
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
    version            BIGINT        NOT NULL DEFAULT 0 -- JPA @Version optimistic lock
);

-- M06 Listing: Allowed or restricted cargo/material categories per listing
CREATE TABLE listing_materials (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    listing_id    UUID        NOT NULL REFERENCES listings(id) ON DELETE CASCADE,
    material_code VARCHAR(40) NOT NULL,
    is_allowed    BOOLEAN     NOT NULL DEFAULT TRUE,
    notes         VARCHAR(255),
    UNIQUE (listing_id, material_code)
);

-- M06 Listing: Planned route waypoints (Origin, Waypoints, Destination)
CREATE TABLE listing_routes (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    listing_id        UUID        NOT NULL REFERENCES listings(id) ON DELETE CASCADE,
    seq_no            INTEGER     NOT NULL CHECK (seq_no >= 1),
    point_type        VARCHAR(20) NOT NULL CHECK (point_type IN ('ORIGIN', 'WAYPOINT', 'DESTINATION')),
    location          GEOGRAPHY(Point, 4326) NOT NULL,
    city_name         VARCHAR(120),
    estimated_arrival TIMESTAMPTZ,
    UNIQUE (listing_id, seq_no)
);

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
    offered_price     NUMERIC(12,2) NOT NULL CHECK (offered_price >= 0),
    status            VARCHAR(25)   NOT NULL DEFAULT 'REQUESTED' CHECK (status IN (
        'PENDING_APPROVAL', 'REQUESTED', 'ON_HOLD', 'ACCEPTED',
        'REJECTED', 'CANCELLED', 'EXPIRED', 'AUTO_DECLINED'
    )),
    hold_used         BOOLEAN       NOT NULL DEFAULT FALSE,
    hold_expires_at   TIMESTAMPTZ,
    response_deadline TIMESTAMPTZ   NOT NULL,
    version           BIGINT        NOT NULL DEFAULT 0 -- JPA @Version optimistic lock
);

-- M10 Trip Execution: Layer 3 (Shipments)
CREATE TABLE shipments (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    booking_request_id UUID        NOT NULL REFERENCES booking_requests(id),
    customer_id        UUID        NOT NULL REFERENCES users(id),
    status             VARCHAR(25) NOT NULL DEFAULT 'CREATED' CHECK (status IN (
        'CREATED', 'IN_PROGRESS', 'DELIVERED', 'COMPLETED', 'CANCELLED'
    )),
    created_at         TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- M10 Trip Execution: Multi-leg Trips
CREATE TABLE trips (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    shipment_id       UUID         NOT NULL REFERENCES shipments(id),
    vehicle_id        UUID         NOT NULL REFERENCES vehicles(id),
    driver_id         UUID         REFERENCES drivers(id),
    leg_no            INTEGER      NOT NULL DEFAULT 1,
    pickup_otp_hash   VARCHAR(128) NOT NULL,
    delivery_otp_hash VARCHAR(128) NOT NULL,
    status            VARCHAR(30)  NOT NULL DEFAULT 'CREATED' CHECK (status IN (
        'CREATED', 'DRIVER_ASSIGNED', 'EN_ROUTE_TO_PICKUP', 'ARRIVED_AT_PICKUP',
        'PICKED_UP', 'IN_TRANSIT', 'ARRIVED_AT_DROP', 'DELIVERED', 'COMPLETED'
    )),
    started_at        TIMESTAMPTZ,
    delivered_at      TIMESTAMPTZ
);

-- M10 Trip Execution: Immutable trip state-transition & audit event log
CREATE TABLE trip_events (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    trip_id       UUID        NOT NULL REFERENCES trips(id) ON DELETE CASCADE,
    event_type    VARCHAR(50) NOT NULL,
    from_status   VARCHAR(30),
    to_status     VARCHAR(30) NOT NULL,
    actor_user_id UUID        REFERENCES users(id),
    location      GEOGRAPHY(Point, 4326),
    metadata      JSONB       NOT NULL DEFAULT '{}'::jsonb,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- M10 Trip Execution: Electronic Proof of Delivery (ePOD)
CREATE TABLE pods (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    trip_id       UUID         NOT NULL UNIQUE REFERENCES trips(id),
    receiver_name VARCHAR(120) NOT NULL,
    signature_url VARCHAR(500) NOT NULL,
    remarks       VARCHAR(20)  NOT NULL CHECK (remarks IN ('OK', 'DAMAGED', 'SHORT', 'WET', 'TAMPERED')),
    pod_location  GEOGRAPHY(Point, 4326) NOT NULL,
    captured_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

-- Indexes
CREATE INDEX idx_listings_geo_active ON listings USING GIST (available_location) WHERE status = 'ACTIVE';
CREATE INDEX idx_listings_owner_status ON listings (owner_id, status);
CREATE INDEX idx_listings_vehicle_id ON listings (vehicle_id);
CREATE INDEX idx_listing_routes_geo ON listing_routes USING GIST (location);
CREATE INDEX idx_booking_requests_listing_status ON booking_requests (listing_id, status);
CREATE INDEX idx_booking_requests_customer ON booking_requests (customer_id);
CREATE INDEX idx_booking_requests_pickup_geo ON booking_requests USING GIST (pickup_point);
CREATE INDEX idx_shipments_booking_request ON shipments (booking_request_id);
CREATE INDEX idx_trips_shipment_leg ON trips (shipment_id, leg_no);
CREATE INDEX idx_trips_vehicle_status ON trips (vehicle_id, status);
CREATE INDEX idx_trip_events_trip_created ON trip_events (trip_id, created_at);

COMMIT;
