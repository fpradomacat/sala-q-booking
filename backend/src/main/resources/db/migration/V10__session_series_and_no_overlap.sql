-- Scheduling: recurring sessions and a database-level guarantee against double booking.
CREATE EXTENSION IF NOT EXISTS btree_gist;

ALTER TABLE session ADD COLUMN ends_at TIMESTAMP WITH TIME ZONE;
UPDATE session SET ends_at = starts_at + duration_minutes * INTERVAL '1 minute';
ALTER TABLE session ALTER COLUMN ends_at SET NOT NULL;

-- Sessions created together by a recurrence share a series id (no table: the id is enough).
ALTER TABLE session ADD COLUMN series_id UUID;
CREATE INDEX session_series_idx ON session (series_id, starts_at);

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
