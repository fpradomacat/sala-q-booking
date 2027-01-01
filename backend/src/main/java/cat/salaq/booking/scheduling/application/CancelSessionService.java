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
        cancel(id, SessionScope.THIS);
    }

    /** Cancels the session, and with {@code THIS_AND_FOLLOWING} every later one of its series. */
    @Transactional
    public void cancel(SessionId id, SessionScope scope) {
        var session = sessions.findById(id).orElseThrow(() -> new NotFoundException("Session not found"));
        for (var target : scope.targets(sessions, session)) {
            boolean wasPublic = target.status() == cat.salaq.booking.scheduling.domain.SessionStatus.SCHEDULED;
            sessions.save(target.cancel(clock.instant()));
            if (wasPublic) {
                events.publishEvent(new SessionCancelled(target.id().value()));
            }
        }
    }
}
