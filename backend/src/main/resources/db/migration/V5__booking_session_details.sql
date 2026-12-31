-- Booking needs to know who leads a session (to let them see the roster) and how many
-- people the room holds (the limit an administrator may go up to, R9).
ALTER TABLE session_bookings
    ADD COLUMN instructor_id      UUID,
    ADD COLUMN room_max_capacity INT;

UPDATE session_bookings sb
SET instructor_id      = s.instructor_id,
    room_max_capacity = r.max_capacity
FROM session s
         JOIN room r ON r.id = s.room_id
WHERE s.id = sb.session_id;

ALTER TABLE session_bookings
    ALTER COLUMN instructor_id SET NOT NULL,
    ALTER COLUMN room_max_capacity SET NOT NULL;
