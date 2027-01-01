-- Instructors may propose sessions; an administrator confirms or rejects them.
-- A pending proposal already holds its room and instructor slot, so the two
-- no-overlap constraints now cover it as well.
ALTER TABLE session ADD COLUMN proposed_by UUID;
ALTER TABLE session ADD COLUMN rejection_reason VARCHAR(500);

ALTER TABLE session DROP CONSTRAINT session_room_no_overlap;
ALTER TABLE session DROP CONSTRAINT session_instructor_no_overlap;
ALTER TABLE session
    ADD CONSTRAINT session_room_no_overlap
        EXCLUDE USING gist (room_id WITH =, tstzrange(starts_at, ends_at) WITH &&)
        WHERE (status IN ('SCHEDULED', 'PENDING_APPROVAL'));
ALTER TABLE session
    ADD CONSTRAINT session_instructor_no_overlap
        EXCLUDE USING gist (instructor_id WITH =, tstzrange(starts_at, ends_at) WITH &&)
        WHERE (status IN ('SCHEDULED', 'PENDING_APPROVAL'));
CREATE INDEX session_pending_idx ON session (starts_at) WHERE status = 'PENDING_APPROVAL';
