package cat.salaq.booking.scheduling.application;

import cat.salaq.booking.scheduling.domain.SessionId;
import cat.salaq.booking.scheduling.domain.SessionStatus;
import cat.salaq.booking.identity.UserDirectory;
import cat.salaq.booking.identity.UserSummary;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Use case: one session, as shown in the calendar. */
@Service
@Transactional(readOnly = true)
public class GetSessionService {

    private final SessionRepository sessions;
    private final ActivityRepository activities;
    private final UserDirectory users;
    private final ActivityPhotoService activityPhotos;

    public GetSessionService(
            SessionRepository sessions, ActivityRepository activities, UserDirectory users, ActivityPhotoService activityPhotos) {
        this.activityPhotos = activityPhotos;
        this.sessions = sessions;
        this.activities = activities;
        this.users = users;
    }

    public SessionSummary get(SessionId id) {
        var session =
                sessions.findById(id)
                        .filter(s -> s.status() == SessionStatus.SCHEDULED || s.status() == SessionStatus.CANCELLED)
                        .orElseThrow(() -> new NotFoundException("Session not found"));
        var activity =
                activities.findAllById(List.of(session.activityId())).stream()
                        .findFirst()
                        .orElseThrow(() -> new NotFoundException("Activity not found"));
        var instructor = users.summaries(List.of(session.instructorId())).stream().findFirst();
        return new SessionSummary(
                session.id(),
                session.activityId(),
                activity.name(),
                session.instructorId(),
                session.startsAt(),
                session.endsAt(),
                session.capacity(),
                session.status(),
                activity.description(),
                instructor.map(UserSummary::displayName).orElse(null),
                session.instructions() != null,
                session.seriesId(),
                instructor.map(UserSummary::photoVersion).orElse(null),
                activityPhotos
                        .versions(List.of(new ActivityPhotoService.Key(session.activityId(), session.instructorId())))
                        .get(new ActivityPhotoService.Key(session.activityId(), session.instructorId())));
    }
}
