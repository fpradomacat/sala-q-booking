-- Scheduling module: rooms, activities and sessions.
-- instructor_id intentionally has no foreign key: instructors are users owned by
-- the identity module, and modules must not share tables (ADR-0001).

CREATE TABLE room
(
    id           UUID         NOT NULL,
    name         VARCHAR(120) NOT NULL,
    max_capacity INT          NOT NULL CHECK (max_capacity > 0),
    PRIMARY KEY (id)
);

CREATE TABLE activity
(
    id               UUID          NOT NULL,
    name             VARCHAR(120)  NOT NULL,
    description      VARCHAR(2000) NOT NULL DEFAULT '',
    default_capacity INT           NOT NULL CHECK (default_capacity > 0),
    duration_minutes INT           NOT NULL CHECK (duration_minutes > 0),
    PRIMARY KEY (id)
);

CREATE TABLE session
(
    id               UUID                     NOT NULL,
    activity_id      UUID                     NOT NULL REFERENCES activity (id),
    room_id          UUID                     NOT NULL REFERENCES room (id),
    instructor_id    UUID                     NOT NULL,
    starts_at        TIMESTAMP WITH TIME ZONE NOT NULL,
    duration_minutes INT                      NOT NULL CHECK (duration_minutes > 0),
    capacity         INT                      NOT NULL CHECK (capacity > 0),
    status           VARCHAR(20)              NOT NULL,
    PRIMARY KEY (id)
);

CREATE INDEX session_starts_at_idx ON session (starts_at);

-- Reference data: the one room that exists today (physical limit of 8 people).
INSERT INTO room (id, name, max_capacity)
VALUES ('00000000-0000-0000-0000-00000000a001', 'Sala Q', 8);
