package cat.salaq.booking.scheduling.application;

import cat.salaq.booking.scheduling.domain.Activity;
import cat.salaq.booking.scheduling.domain.ActivityId;
import cat.salaq.booking.scheduling.domain.RuleViolationException;
import cat.salaq.booking.scheduling.domain.Session;
import cat.salaq.booking.scheduling.domain.SessionStatus;
import cat.salaq.booking.identity.UserDirectory;
import cat.salaq.booking.identity.UserSummary;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Use case: list the sessions starting within a time range (the calendar). */
@Service
@Transactional(readOnly = true)
public class ListSessionsService {

    static final Duration MAX_RANGE = Duration.ofDays(92);

    private final SessionRepository sessions;
    private final ActivityRepository activities;
    private final UserDirectory users;
    private final ActivityPhotoService activityPhotos;

    public ListSessionsService(
            SessionRepository sessions, ActivityRepository activities, UserDirectory users, ActivityPhotoService activityPhotos) {
        this.activityPhotos = activityPhotos;
        this.sessions = sessions;
        this.activities = activities;
        this.users = users;
    }

    /** Sessions starting in {@code [from, to)}, ordered by start time. */
    public List<SessionSummary> list(Instant from, Instant to) {
        if (!from.isBefore(to)) {
            throw new RuleViolationException("'from' must be before 'to'");
        }
        if (Duration.between(from, to).compareTo(MAX_RANGE) > 0) {
            throw new RuleViolationException("The range cannot exceed %d days".formatted(MAX_RANGE.toDays()));
        }

        List<Session> found =
                sessions.findStartingBetween(from, to).stream()
                        .filter(s -> s.status() == SessionStatus.SCHEDULED || s.status() == SessionStatus.CANCELLED)
                        .toList();
        var activityIds = found.stream().map(Session::activityId).distinct().toList();
        Map<ActivityId, Activity> byId =
                activities.findAllById(activityIds).stream()
                        .collect(Collectors.toMap(Activity::id, Function.identity()));

        Map<UUID, UserSummary> names =
                users.summaries(found.stream().map(Session::instructorId).distinct().toList()).stream()
                        .collect(Collectors.toMap(UserSummary::id, Function.identity()));

        var pairs = found.stream().map(x -> new ActivityPhotoService.Key(x.activityId(), x.instructorId())).distinct().toList();
        var photoVersions = activityPhotos.versions(pairs);

        return found.stream()
                .map(
                        session ->
                                new SessionSummary(
                                        session.id(),
                                        session.activityId(),
                                        byId.get(session.activityId()).name(),
                                        session.instructorId(),
                                        session.startsAt(),
                                        session.endsAt(),
                                        session.capacity(),
                                        session.status(),
                                        byId.get(session.activityId()).description(),
                                        nameOf(names.get(session.instructorId())),
                                        session.instructions() != null,
                                        session.seriesId(),
                                        names.get(session.instructorId()) == null ? null : names.get(session.instructorId()).photoVersion(),
                                        photoVersions.get(new ActivityPhotoService.Key(session.activityId(), session.instructorId()))))
                .toList();
    }

    private static String nameOf(UserSummary person) {
        return person == null ? null : person.displayName();
    }
}
