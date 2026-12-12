-- Add username, must_change_password, password_changed_at, and partner_api_key for Super-Admin-enrolled users
ALTER TABLE users
    ADD COLUMN IF NOT EXISTS username VARCHAR(80),
    ADD COLUMN IF NOT EXISTS must_change_password BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS password_changed_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS partner_api_key VARCHAR(80);

CREATE UNIQUE INDEX IF NOT EXISTS idx_users_username ON users (username);
