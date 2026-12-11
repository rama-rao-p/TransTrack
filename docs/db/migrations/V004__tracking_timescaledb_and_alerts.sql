-- ============================================================================
-- Migration: V004__tracking_timescaledb_and_alerts.sql
-- Module:    M11-Tracking
-- Purpose:   Create location_pings TimescaleDB hypertable, geofences, and
--            tracking_alerts tables with spatial and time-series indexes.
-- ============================================================================

BEGIN;

-- M11 Tracking: High-frequency GPS telemetry (TimescaleDB Hypertable)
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

-- M11 Tracking: Pickup and Drop Geofences (default 200m radius)
CREATE TABLE geofences (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    trip_id      UUID        NOT NULL REFERENCES trips(id),
    fence_type   VARCHAR(10) NOT NULL CHECK (fence_type IN ('PICKUP', 'DROP')),
    center_point GEOGRAPHY(Point, 4326) NOT NULL,
    radius_m     INTEGER     NOT NULL DEFAULT 200 CHECK (radius_m > 0)
);

-- M11 Tracking: Route deviation, long-stop, overspeed, GPS-lost & geofence alerts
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

CREATE INDEX idx_location_pings_trip_ts ON location_pings (trip_id, ts DESC);
CREATE INDEX idx_location_pings_vehicle_ts ON location_pings (vehicle_id, ts DESC);
CREATE INDEX idx_geofences_center_gist ON geofences USING GIST (center_point);
CREATE INDEX idx_geofences_trip ON geofences (trip_id);
CREATE INDEX idx_tracking_alerts_trip_created ON tracking_alerts (trip_id, created_at DESC);
CREATE INDEX idx_tracking_alerts_vehicle_type ON tracking_alerts (vehicle_id, alert_type);

COMMIT;
