-- Identity: "forgot my password" links. Like verification tokens, only a hash is stored.
CREATE TABLE password_reset_token
(
    token_hash VARCHAR(64)              NOT NULL,
    user_id    UUID                     NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    PRIMARY KEY (token_hash)
);

CREATE INDEX password_reset_token_user_idx ON password_reset_token (user_id);
