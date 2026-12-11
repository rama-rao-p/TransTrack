-- ============================================================================
-- Migration: V002__fleet_drivers_vehicles.sql
-- Module:    M04-Fleet
-- Purpose:   Create drivers, vehicles, vehicle_driver_links, and owner_settings
--            tables with PostGIS GIST and B-tree indexes.
-- ============================================================================

BEGIN;

-- M04 Fleet: Drivers (user_id is NULLABLE until driver accepts invite)
CREATE TABLE drivers (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id        UUID         REFERENCES users(id),
    owner_id       UUID         NOT NULL REFERENCES users(id),
    full_name      VARCHAR(120) NOT NULL,
    phone          VARCHAR(20)  NOT NULL,
    license_number VARCHAR(50)  NOT NULL UNIQUE,
    kyc_status     VARCHAR(20)  NOT NULL DEFAULT 'PENDING' CHECK (kyc_status IN ('PENDING', 'VERIFIED', 'REJECTED')),
    rating         NUMERIC(3,2) NOT NULL DEFAULT 5.00,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

-- M04 Fleet: Vehicles (live location stored in Redis veh:{vehicleId}:loc, not in SQL)
CREATE TABLE vehicles (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    owner_id        UUID         NOT NULL REFERENCES users(id),
    registration_no VARCHAR(30)  NOT NULL UNIQUE,
    category_code   VARCHAR(40)  NOT NULL,
    body_type_code  VARCHAR(40)  NOT NULL,
    capacity_kg     INTEGER      NOT NULL CHECK (capacity_kg > 0),
    capacity_m3     NUMERIC(8,2) NOT NULL CHECK (capacity_m3 > 0),
    home_base_point GEOGRAPHY(Point, 4326) NOT NULL,
    status          VARCHAR(35)  NOT NULL DEFAULT 'AVAILABLE' CHECK (status IN (
        'AVAILABLE', 'LISTED', 'BOOKED', 'ON_TRIP',
        'AVAILABLE_FOR_RETURN_LOAD', 'UNDER_MAINTENANCE', 'INACTIVE'
    )),
    is_verified     BOOLEAN      NOT NULL DEFAULT FALSE,
    version         BIGINT       NOT NULL DEFAULT 0,
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

-- M04 Fleet: Historical & active vehicle-to-driver assignments
CREATE TABLE vehicle_driver_links (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    vehicle_id  UUID NOT NULL REFERENCES vehicles(id) ON DELETE CASCADE,
    driver_id   UUID NOT NULL REFERENCES drivers(id) ON DELETE CASCADE,
    from_date   DATE NOT NULL,
    to_date     DATE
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

CREATE INDEX idx_drivers_owner_id ON drivers (owner_id);
CREATE INDEX idx_drivers_user_id ON drivers (user_id);
CREATE INDEX idx_vehicles_home_base_gist ON vehicles USING GIST (home_base_point);
CREATE INDEX idx_vehicles_owner_status ON vehicles (owner_id, status);
CREATE INDEX idx_vehicle_driver_links_vehicle ON vehicle_driver_links (vehicle_id, from_date, to_date);
CREATE INDEX idx_vehicle_driver_links_driver ON vehicle_driver_links (driver_id);

COMMIT;
