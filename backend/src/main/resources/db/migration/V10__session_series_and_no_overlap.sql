-- Scheduling: recurring sessions and a database-level guarantee against double booking.
CREATE EXTENSION IF NOT EXISTS btree_gist;

ALTER TABLE session ADD COLUMN ends_at TIMESTAMP WITH TIME ZONE;
UPDATE session SET ends_at = starts_at + duration_minutes * INTERVAL '1 minute';
ALTER TABLE session ALTER COLUMN ends_at SET NOT NULL;

-- Sessions created together by a recurrence share a series id (no table: the id is enough).
ALTER TABLE session ADD COLUMN series_id UUID;
CREATE INDEX session_series_idx ON session (series_id, starts_at);

-- Sessions created before this rule may already overlap, and the constraints below would refuse
-- to exist. Resolve it the way R7 would: of any two overlapping live sessions (same room or same
-- instructor) the one that starts first (then the lowest id) is kept, and the other is cancelled
-- together with its bookings. Normal data has no such pair, so this normally changes nothing.
WITH clashing AS (
    UPDATE session s
        SET status = 'CANCELLED'
        WHERE s.status = 'SCHEDULED'
            AND EXISTS (SELECT 1
                        FROM session o
                        WHERE o.id <> s.id
                          AND o.status = 'SCHEDULED'
                          AND tstzrange(o.starts_at, o.ends_at) && tstzrange(s.starts_at, s.ends_at)
                          AND (o.room_id = s.room_id OR o.instructor_id = s.instructor_id)
                          AND (o.starts_at < s.starts_at OR (o.starts_at = s.starts_at AND o.id < s.id)))
        RETURNING s.id)
UPDATE booking b
SET status = 'CANCELLED_BY_STUDIO'
WHERE b.session_id IN (SELECT id FROM clashing)
  AND b.status IN ('CONFIRMED', 'WAITLISTED');
UPDATE session_bookings sb
SET cancelled = TRUE
FROM session s
WHERE sb.session_id = s.id
  AND s.status = 'CANCELLED';

-- A room hosts one live session at a time, and an instructor leads one at a time. The
-- application checks first to give a useful message; this is what holds when two requests race.
ALTER TABLE session
    ADD CONSTRAINT session_room_no_overlap
        EXCLUDE USING gist (room_id WITH =, tstzrange(starts_at, ends_at) WITH &&)
        WHERE (status = 'SCHEDULED');
ALTER TABLE session
    ADD CONSTRAINT session_instructor_no_overlap
        EXCLUDE USING gist (instructor_id WITH =, tstzrange(starts_at, ends_at) WITH &&)
        WHERE (status = 'SCHEDULED');
