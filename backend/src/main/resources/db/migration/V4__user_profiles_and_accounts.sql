CREATE TABLE user_profiles (
    profile_code VARCHAR(16) PRIMARY KEY,
    full_name VARCHAR(64) NOT NULL,
    date_of_birth VARCHAR(10) NOT NULL DEFAULT '',
    hometown VARCHAR(64) NOT NULL DEFAULT '',
    phone VARCHAR(32) NOT NULL DEFAULT '',
    email VARCHAR(128) NOT NULL DEFAULT '',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE user_accounts (
    id UUID PRIMARY KEY,
    profile_code VARCHAR(16) NOT NULL UNIQUE REFERENCES user_profiles(profile_code),
    username VARCHAR(64) NOT NULL UNIQUE,
    password_hash VARCHAR(256) NOT NULL,
    failed_attempts INTEGER NOT NULL DEFAULT 0,
    locked_until TIMESTAMPTZ,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE user_access_tokens (
    token_hash VARCHAR(64) PRIMARY KEY,
    account_id UUID NOT NULL REFERENCES user_accounts(id),
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_user_tokens_expiry ON user_access_tokens(expires_at);
ALTER TABLE card_accounts ADD COLUMN profile_code VARCHAR(16) REFERENCES user_profiles(profile_code);
CREATE INDEX idx_cards_profile ON card_accounts(profile_code);
CREATE UNIQUE INDEX uq_profile_current_card ON card_accounts(profile_code)
    WHERE profile_code IS NOT NULL AND lifecycle_status <> 'REVOKED';
-- Existing database-only cards stay unassigned. They cannot authorize a physical card.
-- New cards do not store PIN hashes; existing legacy data is retained for migration review.
