-- Long-lived sign-in tokens, kept only as hashes. Each one is used once: refreshing replaces it.
CREATE TABLE refresh_token
(
    token_hash  VARCHAR(64)              NOT NULL,
    user_id     UUID                     NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    expires_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    replaced_at TIMESTAMP WITH TIME ZONE,
    PRIMARY KEY (token_hash)
);

CREATE INDEX refresh_token_user_idx ON refresh_token (user_id);
