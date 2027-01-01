package cat.salaq.booking.booking.application;

import cat.salaq.booking.booking.domain.Booking;
import cat.salaq.booking.identity.UserDirectory;
import cat.salaq.booking.booking.domain.BookingPolicy;
import java.time.Clock;
import cat.salaq.booking.booking.BookingNotice;
import cat.salaq.booking.booking.BookingNotice.Kind;
import cat.salaq.booking.booking.domain.BookingStatus;
import org.springframework.context.ApplicationEventPublisher;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Use case: a client books a spot, or joins the waiting list when the session is full. */
@Service
public class BookSessionService {

    private final SessionBookingsRepository sessions;
    private final TransactionalRetry retry;
    private final BookingPolicy policy;
    private final Clock clock;
    private final UserDirectory users;
    private final ApplicationEventPublisher events;

    public BookSessionService(
            SessionBookingsRepository sessions,
            TransactionalRetry retry,
            BookingPolicy policy,
            Clock clock,
            UserDirectory users,
            ApplicationEventPublisher events) {
        this.events = events;
        this.sessions = sessions;
        this.retry = retry;
        this.policy = policy;
        this.clock = clock;
        this.users = users;
    }

    public Booking book(UUID sessionId, UUID clientId) {
        if (!users.isEmailVerified(clientId)) {
            throw new EmailNotVerifiedException();
        }
        return retry.run(
                () -> {
                    var session =
                            sessions.findBySessionId(sessionId)
                                    .orElseThrow(() -> new NotFoundException("Session not found"));
                    var booking = session.book(clientId, clock.instant(), policy);
                    sessions.save(session);
                    events.publishEvent(
                            new BookingNotice(
                                    booking.status() == BookingStatus.CONFIRMED ? Kind.BOOKED : Kind.WAITLISTED,
                                    sessionId,
                                    clientId));
                    return booking;
                });
    }
}
