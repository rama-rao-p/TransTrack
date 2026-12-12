-- ============================================================================
-- Migration: V001__init_extensions_and_identity.sql
-- Module:    M01-Identity, M03-KYC
-- Purpose:   Initialize PostgreSQL extensions (pgcrypto, postgis, timescaledb)
--            and create identity, role, and KYC document tables.
-- ============================================================================

BEGIN;

CREATE EXTENSION IF NOT EXISTS "pgcrypto";
CREATE EXTENSION IF NOT EXISTS "postgis";
CREATE EXTENSION IF NOT EXISTS "timescaledb";

-- M01 Identity: Phone-first + Admin-enrolled credential users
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
CREATE UNIQUE INDEX idx_users_username_lower ON users (LOWER(username)) WHERE username IS NOT NULL;

-- M01 Identity: Multi-role assignments (CUSTOMER, OWNER, DRIVER, BIZ_*, ADMIN_*, PARTNER_API)
CREATE TABLE user_roles (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    role        VARCHAR(30) NOT NULL,
    company_id  UUID,
    granted_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (user_id, role, company_id)
);

-- M03 KYC: Verification documents for Users, Drivers, and Vehicles
CREATE TABLE kyc_documents (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id          UUID         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    entity_type      VARCHAR(20)  NOT NULL CHECK (entity_type IN ('USER', 'DRIVER', 'VEHICLE')),
    entity_id        UUID         NOT NULL,
    doc_type         VARCHAR(30)  NOT NULL CHECK (doc_type IN (
        'AADHAAR', 'PAN', 'GST', 'RC_BOOK', 'INSURANCE', 'PERMIT', 'FITNESS', 'PUC', 'DRIVING_LICENSE'
    )),
    doc_number       VARCHAR(80)  NOT NULL,
    file_url         VARCHAR(500) NOT NULL,
    status           VARCHAR(20)  NOT NULL DEFAULT 'PENDING' CHECK (status IN (
        'PENDING', 'AUTO_VERIFIED', 'APPROVED', 'VERIFIED', 'REJECTED', 'EXPIRED'
    )),
    rejection_reason VARCHAR(500),
    verified_by      UUID         REFERENCES users(id),
    verified_at      TIMESTAMPTZ,
    expires_at       DATE,
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_users_phone ON users (phone);
CREATE INDEX idx_user_roles_user_id ON user_roles (user_id);
CREATE INDEX idx_kyc_documents_user_id ON kyc_documents (user_id);
CREATE INDEX idx_kyc_documents_entity ON kyc_documents (entity_type, entity_id);
CREATE INDEX idx_kyc_documents_status ON kyc_documents (status);

COMMIT;
