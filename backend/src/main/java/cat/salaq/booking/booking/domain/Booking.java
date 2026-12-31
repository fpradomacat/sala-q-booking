package cat.salaq.booking.booking.domain;

import java.time.Instant;
import java.util.UUID;

/**
 * One client's place in a session, either a confirmed spot or a place in the queue.
 *
 * @param position order of arrival inside the session; the waiting list is served in this order
 */
public record Booking(BookingId id, UUID clientId, BookingStatus status, int position, Instant requestedAt) {

    Booking withStatus(BookingStatus newStatus) {
        return new Booking(id, clientId, newStatus, position, requestedAt);
    }
}
