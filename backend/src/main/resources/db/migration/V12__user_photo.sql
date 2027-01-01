-- Optional profile photo, kept apart from app_user so that user queries never load the bytes.
CREATE TABLE user_photo
(
    user_id      UUID PRIMARY KEY REFERENCES app_user (id) ON DELETE CASCADE,
    content_type VARCHAR(50)              NOT NULL,
    bytes        BYTEA                    NOT NULL,
    updated_at   TIMESTAMP WITH TIME ZONE NOT NULL
);
