-- ============================================================================
-- Migration: V002__fleet_drivers_vehicles.sql
-- Module:    M04-Fleet
-- Purpose:   Create 4-table normalized Driver & Fleet schema:
--            1. drivers (1:1 Driver Profile linked to users.id)
--            2. owner_driver_relationships (M:N multi-Owner consent & active relationships)
--            3. vehicles (onboarded by ADMIN_OPS, default status = UNAVAILABLE)
--            4. vehicle_driver_links (concurrency-locked active Vehicle-Driver Assignments)
--            plus owner_settings, PostGIS GIST indexes, and partial UNIQUE indexes.
-- ============================================================================

BEGIN;

-- M04 Fleet: Driver Profile (1:1 with users; supports working across multiple Owners)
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

-- M04 Fleet: Owner-Driver Relationship (consent-gated M:N between Owners and Driver Profiles)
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

-- M04 Fleet: Vehicles (onboarded by ADMIN_OPS with MinIO docs; hidden from Customers while UNAVAILABLE)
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

-- M04 Fleet: Vehicle-Driver Assignment (requires ACTIVE owner_driver_relationship & VERIFIED driver KYC)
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

-- M04 Fleet / M08 / M09: Owner operational preferences
CREATE TABLE owner_settings (
    id                           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    owner_id                     UUID        NOT NULL UNIQUE REFERENCES users(id) ON DELETE CASCADE,
    auto_accept_return_load      BOOLEAN     NOT NULL DEFAULT FALSE,
    default_response_window_mins INTEGER     NOT NULL DEFAULT 30 CHECK (default_response_window_mins > 0),
    allow_hold_option            BOOLEAN     NOT NULL DEFAULT TRUE,
    max_hold_mins                INTEGER     NOT NULL DEFAULT 30 CHECK (max_hold_mins > 0),
    notify_via_sms               BOOLEAN     NOT NULL DEFAULT TRUE,
    notify_via_push              BOOLEAN     NOT NULL DEFAULT TRUE,
    updated_at                   TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_drivers_user_id ON drivers (user_id);
CREATE INDEX idx_owner_driver_rel_owner ON owner_driver_relationships (owner_id, status);
CREATE INDEX idx_owner_driver_rel_driver ON owner_driver_relationships (driver_id, status);
CREATE INDEX idx_vehicles_home_base_gist ON vehicles USING GIST (home_base_point);
CREATE INDEX idx_vehicles_owner_status ON vehicles (owner_id, status);
CREATE INDEX idx_vehicle_driver_links_owner ON vehicle_driver_links (owner_id, status);
CREATE INDEX idx_vehicle_driver_links_vehicle ON vehicle_driver_links (vehicle_id, from_date, to_date);
CREATE INDEX idx_vehicle_driver_links_driver ON vehicle_driver_links (driver_id);

-- Concurrency locks: prevent duplicate active assignments per vehicle or per driver
CREATE UNIQUE INDEX ux_vehicle_driver_links_active_vehicle
    ON vehicle_driver_links (vehicle_id) WHERE status = 'ACTIVE';
CREATE UNIQUE INDEX ux_vehicle_driver_links_active_driver
    ON vehicle_driver_links (driver_id) WHERE status = 'ACTIVE';

COMMIT;
