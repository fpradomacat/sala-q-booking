package cat.salaq.booking.booking.application;

import cat.salaq.booking.booking.BookingNotice;
import cat.salaq.booking.booking.BookingNotice.Kind;
import cat.salaq.booking.booking.domain.Booking;
import cat.salaq.booking.booking.domain.BookingId;
import cat.salaq.booking.booking.domain.BookingPolicy;
import java.time.Clock;
import java.util.Optional;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

/** Use case: cancel a booking or leave the waiting list; a freed spot is passed on. */
@Service
public class CancelBookingService {

    private final SessionBookingsRepository sessions;
    private final TransactionalRetry retry;
    private final BookingPolicy policy;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    public CancelBookingService(
            SessionBookingsRepository sessions,
            TransactionalRetry retry,
            BookingPolicy policy,
            Clock clock,
            ApplicationEventPublisher events) {
        this.events = events;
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
                    boolean byStudio = requester.mayRun(session.instructorId()) && !booking.clientId().equals(requester.userId());
                    if (!byStudio && !requester.admin() && !booking.clientId().equals(requester.userId())) {
                        throw new NotFoundException("Booking not found");
                    }
                    var promoted = session.cancel(bookingId, byStudio || requester.admin(), clock.instant(), policy);
                    sessions.save(session);
                    // Published inside the transaction: listeners only run if it commits (a retry
                    // after a conflict therefore never notifies twice).
                    promoted.ifPresent(
                            p -> events.publishEvent(new BookingNotice(Kind.PROMOTED_FROM_WAITLIST, session.sessionId(), p.clientId())));
                    events.publishEvent(
                            new BookingNotice(
                                    byStudio ? Kind.REMOVED_BY_STUDIO : Kind.CANCELLED_BY_CLIENT,
                                    session.sessionId(),
                                    booking.clientId()));
                    return promoted;
                });
    }
}
