package cat.salaq.booking.booking.application;

import cat.salaq.booking.booking.domain.Booking;
import cat.salaq.booking.booking.domain.BookingId;
import cat.salaq.booking.booking.domain.BookingPolicy;
import java.time.Clock;
import java.util.Optional;
import org.springframework.stereotype.Service;

/** Use case: cancel a booking or leave the waiting list; a freed spot is passed on. */
@Service
public class CancelBookingService {

    private final SessionBookingsRepository sessions;
    private final TransactionalRetry retry;
    private final BookingPolicy policy;
    private final Clock clock;

    public CancelBookingService(
            SessionBookingsRepository sessions, TransactionalRetry retry, BookingPolicy policy, Clock clock) {
        this.sessions = sessions;
        this.retry = retry;
        this.policy = policy;
        this.clock = clock;
    }

    /**
     * Someone else's booking looks exactly like a missing one to a client, so ids cannot be probed.
     *
     * @return the booking that took the freed spot, if somebody was waiting
     */
    public Optional<Booking> cancel(BookingId bookingId, Requester requester) {
        return retry.run(
                () -> {
                    var session =
                            sessions.findByBookingId(bookingId)
                                    .orElseThrow(() -> new NotFoundException("Booking not found"));
                    var booking =
                            session.bookings().stream()
                                    .filter(b -> b.id().equals(bookingId))
                                    .findFirst()
                                    .orElseThrow();
                    if (!requester.admin() && !booking.clientId().equals(requester.userId())) {
                        throw new NotFoundException("Booking not found");
                    }
                    var promoted = session.cancel(bookingId, requester.admin(), clock.instant(), policy);
                    sessions.save(session);
                    return promoted;
                });
    }
}
