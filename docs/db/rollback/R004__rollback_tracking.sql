-- ============================================================================
-- Rollback: R004__rollback_tracking.sql
-- Reverts:  V004__tracking_timescaledb_and_alerts.sql
-- ============================================================================

BEGIN;

DROP TABLE IF EXISTS tracking_alerts;
DROP TABLE IF EXISTS geofences;
DROP TABLE IF EXISTS location_pings;

COMMIT;
