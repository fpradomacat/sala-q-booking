package cat.salaq.booking.booking.application;

import cat.salaq.booking.booking.domain.Booking;
import cat.salaq.booking.booking.domain.BookingPolicy;
import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Use case: a client books a spot, or joins the waiting list when the session is full. */
@Service
public class BookSessionService {

    private final SessionBookingsRepository sessions;
    private final TransactionalRetry retry;
    private final BookingPolicy policy;
    private final Clock clock;

    public BookSessionService(
            SessionBookingsRepository sessions, TransactionalRetry retry, BookingPolicy policy, Clock clock) {
        this.sessions = sessions;
        this.retry = retry;
        this.policy = policy;
        this.clock = clock;
    }

    public Booking book(UUID sessionId, UUID clientId) {
        return retry.run(
                () -> {
                    var session =
                            sessions.findBySessionId(sessionId)
                                    .orElseThrow(() -> new NotFoundException("Session not found"));
                    var booking = session.book(clientId, clock.instant(), policy);
                    sessions.save(session);
                    return booking;
                });
    }
}
