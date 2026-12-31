package cat.salaq.booking.scheduling.application;

import cat.salaq.booking.scheduling.SessionCancelled;
import cat.salaq.booking.scheduling.domain.SessionId;
import java.time.Clock;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Use case: cancel a session that has not started yet. */
@Service
public class CancelSessionService {

    private final SessionRepository sessions;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public CancelSessionService(SessionRepository sessions, ApplicationEventPublisher events, Clock clock) {
        this.sessions = sessions;
        this.events = events;
        this.clock = clock;
    }

    @Transactional
    public void cancel(SessionId id) {
        var session = sessions.findById(id).orElseThrow(() -> new NotFoundException("Session not found"));
        sessions.save(session.cancel(clock.instant()));
        events.publishEvent(new SessionCancelled(id.value()));
    }
}
