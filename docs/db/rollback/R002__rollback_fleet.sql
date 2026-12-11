-- ============================================================================
-- Rollback: R002__rollback_fleet.sql
-- Reverts:  V002__fleet_drivers_vehicles.sql
-- ============================================================================

BEGIN;

DROP TABLE IF EXISTS owner_settings;
DROP TABLE IF EXISTS vehicle_driver_links;
DROP TABLE IF EXISTS owner_driver_relationships;
DROP TABLE IF EXISTS vehicles;
DROP TABLE IF EXISTS drivers;

COMMIT;
