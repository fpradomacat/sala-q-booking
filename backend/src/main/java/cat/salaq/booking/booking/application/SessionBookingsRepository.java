package cat.salaq.booking.booking.application;

import cat.salaq.booking.booking.domain.BookingId;
import cat.salaq.booking.booking.domain.SessionBookings;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Port for the aggregate. Loading and saving must happen in the same transaction;
 * {@link #save} throws {@link ConcurrentBookingUpdateException} when another transaction
 * changed the same session in between.
 */
public interface SessionBookingsRepository {

    Optional<SessionBookings> findBySessionId(UUID sessionId);

    /** Like {@link #findBySessionId} but only to look: it takes no part in concurrency control. */
    Optional<SessionBookings> inspect(UUID sessionId);

    Optional<SessionBookings> findByBookingId(BookingId bookingId);

    void save(SessionBookings session);

    /** Counts of confirmed and waiting bookings for the sessions starting in {@code [from, to)}. */
    List<SessionAvailability> findAvailability(Instant from, Instant to);

    /** The client's bookings, most recent session first. */
    List<MyBooking> findByClient(UUID clientId);
}
