package cat.salaq.booking.scheduling.application;

import cat.salaq.booking.scheduling.SessionLookup;
import cat.salaq.booking.scheduling.domain.SessionId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
class SessionLookupService implements SessionLookup {

    private final SessionRepository sessions;
    private final ActivityRepository activities;

    SessionLookupService(SessionRepository sessions, ActivityRepository activities) {
        this.sessions = sessions;
        this.activities = activities;
    }

    @Override
    public Optional<SessionInfo> find(UUID sessionId) {
        return sessions.findById(new SessionId(sessionId))
                .flatMap(
                        session ->
                                activities.findAllById(List.of(session.activityId())).stream()
                                        .findFirst()
                                        .map(a -> new SessionInfo(a.name(), session.startsAt(), session.instructions(), session.endsAt())));
    }
}
