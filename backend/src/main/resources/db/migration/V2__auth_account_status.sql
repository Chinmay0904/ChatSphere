-- V2__auth_account_status.sql
-- Phase 2: account lifecycle separate from presence (users.status stays ONLINE/AWAY/OFFLINE).
ALTER TABLE users
    ADD COLUMN account_status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
        CHECK (account_status IN ('ACTIVE', 'SUSPENDED', 'DELETED'));

ALTER TABLE users
    ADD COLUMN last_login_at TIMESTAMPTZ;

-- User search matches username and display name prefix, case-insensitively.
-- ux_users_username_lower already serves the username side.
CREATE INDEX ix_users_display_name_lower ON users (LOWER(display_name));

-- Soft-deleted accounts must not keep a usable unique identity? They keep rows, so no
-- constraint change is required; lookups filter account_status in the service layer.
