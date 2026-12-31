package cat.salaq.booking.scheduling.application;

import cat.salaq.booking.scheduling.domain.SessionId;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Use case: one session, as shown in the calendar. */
@Service
@Transactional(readOnly = true)
public class GetSessionService {

    private final SessionRepository sessions;
    private final ActivityRepository activities;

    public GetSessionService(SessionRepository sessions, ActivityRepository activities) {
        this.sessions = sessions;
        this.activities = activities;
    }

    public SessionSummary get(SessionId id) {
        var session = sessions.findById(id).orElseThrow(() -> new NotFoundException("Session not found"));
        var activity =
                activities.findAllById(List.of(session.activityId())).stream()
                        .findFirst()
                        .orElseThrow(() -> new NotFoundException("Activity not found"));
        return new SessionSummary(
                session.id(),
                session.activityId(),
                activity.name(),
                session.instructorId(),
                session.startsAt(),
                session.endsAt(),
                session.capacity(),
                session.status());
    }
}
