-- Identity: a client must prove they own their e-mail before booking.
-- Accounts that already exist (bootstrap admin, staff) count as verified.
ALTER TABLE app_user ADD COLUMN email_verified BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE app_user ALTER COLUMN email_verified SET DEFAULT FALSE;

-- Only a hash of each token is stored: a leaked table cannot be used to verify anybody.
CREATE TABLE email_verification_token
(
    token_hash VARCHAR(64)              NOT NULL,
    user_id    UUID                     NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    PRIMARY KEY (token_hash)
);

CREATE INDEX email_verification_token_user_idx ON email_verification_token (user_id);
