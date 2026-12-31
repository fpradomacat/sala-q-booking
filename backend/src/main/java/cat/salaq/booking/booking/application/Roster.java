package cat.salaq.booking.booking.application;

import cat.salaq.booking.booking.domain.BookingStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Who is in a session. Only for administrators and the session's instructor.
 *
 * @param email only filled in for administrators
 */
public record Roster(
        UUID sessionId,
        Instant startsAt,
        int capacity,
        int roomMaxCapacity,
        boolean cancelled,
        List<Entry> entries) {

    public record Entry(
            UUID bookingId, UUID clientId, String displayName, String email, BookingStatus status, int position) {}
}
