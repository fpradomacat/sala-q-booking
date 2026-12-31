package cat.salaq.booking.booking.application;

import cat.salaq.booking.booking.domain.BookingPolicy;
import cat.salaq.booking.booking.domain.RuleViolationException;
import cat.salaq.booking.booking.domain.SessionBookings;
import cat.salaq.booking.scheduling.CapacityChangeRejected;
import cat.salaq.booking.scheduling.SessionCapacityChanged;
import java.time.Clock;
import cat.salaq.booking.scheduling.SessionCancelled;
import cat.salaq.booking.scheduling.SessionScheduled;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Keeps booking's own view of sessions in line with what scheduling publishes (ADR-0002).
 * The listeners run synchronously inside the publisher's transaction, so a session and
 * its booking view appear and disappear together.
 */
@Component
class SessionViewUpdater {

    private final SessionBookingsRepository sessions;
    private final BookingPolicy policy;
    private final Clock clock;

    SessionViewUpdater(SessionBookingsRepository sessions, BookingPolicy policy, Clock clock) {
        this.sessions = sessions;
        this.policy = policy;
        this.clock = clock;
    }

    @EventListener
    void on(SessionScheduled event) {
        if (sessions.findBySessionId(event.sessionId()).isEmpty()) {
            sessions.save(
                    SessionBookings.open(
                            event.sessionId(),
                            event.instructorId(),
                            event.startsAt(),
                            event.capacity(),
                            event.roomMaxCapacity()));
        }
    }

    /**
     * Scheduling announces a new capacity; if too many people are already confirmed the change is
     * refused (R8) by throwing, which undoes it in scheduling too. More room promotes the queue.
     */
    @EventListener
    void on(SessionCapacityChanged event) {
        sessions.findBySessionId(event.sessionId())
                .ifPresent(
                        session -> {
                            try {
                                session.changeCapacity(event.capacity(), clock.instant(), policy);
                            } catch (RuleViolationException refused) {
                                throw new CapacityChangeRejected(refused.getMessage());
                            }
                            sessions.save(session);
                        });
    }

    @EventListener
    void on(SessionCancelled event) {
        sessions.findBySessionId(event.sessionId())
                .ifPresent(
                        session -> {
                            session.cancelSession();
                            sessions.save(session);
                        });
    }
}
