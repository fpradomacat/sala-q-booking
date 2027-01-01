-- A banner picture per activity: each instructor may set theirs, and an administrator a default.
-- owner_id is the instructor's id, or the nil UUID for the default photo.
CREATE TABLE activity_photo
(
    activity_id  UUID                     NOT NULL REFERENCES activity (id) ON DELETE CASCADE,
    owner_id     UUID                     NOT NULL,
    content_type VARCHAR(50)              NOT NULL,
    bytes        BYTEA                    NOT NULL,
    updated_at   TIMESTAMP WITH TIME ZONE NOT NULL,
    PRIMARY KEY (activity_id, owner_id)
);
