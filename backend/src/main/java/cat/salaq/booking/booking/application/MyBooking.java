package cat.salaq.booking.booking.application;

import cat.salaq.booking.booking.domain.BookingStatus;
import java.time.Instant;
import java.util.UUID;

/**
 * A client's booking as shown in their own list.
 *
 * @param activityName what the session is; null only if scheduling no longer knows it
 * @param waitlistPosition 1 for the next person to be promoted; null unless waiting
 */
public record MyBooking(
        UUID bookingId,
        UUID sessionId,
        Instant startsAt,
        BookingStatus status,
        String activityName,
        Integer waitlistPosition) {

    /** As stored, before the name and the place in the queue are added. */
    public MyBooking(UUID bookingId, UUID sessionId, Instant startsAt, BookingStatus status) {
        this(bookingId, sessionId, startsAt, status, null, null);
    }

    MyBooking described(String activityName, Integer waitlistPosition) {
        return new MyBooking(bookingId, sessionId, startsAt, status, activityName, waitlistPosition);
    }
}
