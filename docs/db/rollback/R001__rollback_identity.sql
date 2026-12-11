-- ============================================================================
-- Rollback: R001__rollback_identity.sql
-- Reverts:  V001__init_extensions_and_identity.sql
-- ============================================================================

BEGIN;

DROP TABLE IF EXISTS kyc_documents;
DROP TABLE IF EXISTS user_roles;
DROP TABLE IF EXISTS users;

-- Extensions (pgcrypto, postgis, timescaledb) are intentionally preserved
-- in case other schemas or databases on the instance depend on them.

COMMIT;
