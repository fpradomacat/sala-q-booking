package cat.salaq.booking.booking.application;

import cat.salaq.booking.booking.BookingNotice;
import cat.salaq.booking.booking.BookingNotice.Kind;
import cat.salaq.booking.booking.domain.Booking;
import cat.salaq.booking.identity.UserDirectory;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

/** Use case: an administrator or the session's instructor puts a person in a session, even if it is full (R9). */
@Service
public class EnrolClientService {

    private final SessionBookingsRepository sessions;
    private final UserDirectory users;
    private final TransactionalRetry retry;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    public EnrolClientService(
            SessionBookingsRepository sessions,
            UserDirectory users,
            TransactionalRetry retry,
            Clock clock,
            ApplicationEventPublisher events) {
        this.events = events;
        this.sessions = sessions;
        this.users = users;
        this.retry = retry;
        this.clock = clock;
    }

    public Booking enrol(UUID sessionId, UUID clientId, Requester requester) {
        if (users.summaries(List.of(clientId)).isEmpty()) {
            throw new NotFoundException("Person not found");
        }
        return retry.run(
                () -> {
                    var session =
                            sessions.findBySessionId(sessionId)
                                    .orElseThrow(() -> new NotFoundException("Session not found"));
                    if (!requester.mayRun(session.instructorId())) {
                        throw new ForbiddenException("Only an admin or the session's instructor can put people in it");
                    }
                    var booking = session.enrol(clientId, clock.instant());
                    sessions.save(session);
                    events.publishEvent(new BookingNotice(Kind.ENROLLED_BY_STUDIO, sessionId, clientId));
                    return booking;
                });
    }
}
