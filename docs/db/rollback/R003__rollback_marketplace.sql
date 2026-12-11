-- ============================================================================
-- Rollback: R003__rollback_marketplace.sql
-- Reverts:  V003__marketplace_listings_requests_trips.sql
-- ============================================================================

BEGIN;

DROP TABLE IF EXISTS pods;
DROP TABLE IF EXISTS trip_events;
DROP TABLE IF EXISTS trips;
DROP TABLE IF EXISTS shipments;
DROP TABLE IF EXISTS booking_requests;
DROP TABLE IF EXISTS listing_routes;
DROP TABLE IF EXISTS listing_materials;
DROP TABLE IF EXISTS listings;

COMMIT;
