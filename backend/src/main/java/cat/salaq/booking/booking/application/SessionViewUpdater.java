package cat.salaq.booking.booking.application;

import cat.salaq.booking.booking.domain.SessionBookings;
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

    SessionViewUpdater(SessionBookingsRepository sessions) {
        this.sessions = sessions;
    }

    @EventListener
    void on(SessionScheduled event) {
        if (sessions.findBySessionId(event.sessionId()).isEmpty()) {
            sessions.save(SessionBookings.open(event.sessionId(), event.startsAt(), event.capacity()));
        }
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
