-- booking's own view of a session (ADR-0002) and the bookings made in it.
-- No foreign key to scheduling's tables: modules only share ids and events.
CREATE TABLE session_bookings
(
    session_id UUID                     NOT NULL,
    starts_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    capacity   INT                      NOT NULL CHECK (capacity > 0),
    cancelled  BOOLEAN                  NOT NULL,
    -- optimistic lock: every change to the aggregate increments it
    version    BIGINT                   NOT NULL,
    PRIMARY KEY (session_id)
);

CREATE TABLE booking
(
    id           UUID                     NOT NULL,
    session_id   UUID                     NOT NULL REFERENCES session_bookings (session_id),
    client_id    UUID                     NOT NULL,
    status       VARCHAR(20)              NOT NULL,
    position     INT                      NOT NULL CHECK (position > 0),
    requested_at TIMESTAMP WITH TIME ZONE NOT NULL,
    PRIMARY KEY (id),
    UNIQUE (session_id, position)
);

-- R2 as a last line of defence: one active booking per client and session.
CREATE UNIQUE INDEX booking_one_active_per_client_idx
    ON booking (session_id, client_id)
    WHERE status IN ('CONFIRMED', 'WAITLISTED');

CREATE INDEX booking_client_idx ON booking (client_id);

-- Sessions scheduled before this module existed.
INSERT INTO session_bookings (session_id, starts_at, capacity, cancelled, version)
SELECT id, starts_at, capacity, status = 'CANCELLED', 0
FROM session;
