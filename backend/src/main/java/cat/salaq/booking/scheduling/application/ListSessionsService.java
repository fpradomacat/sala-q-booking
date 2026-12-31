package cat.salaq.booking.scheduling.application;

import cat.salaq.booking.scheduling.domain.Activity;
import cat.salaq.booking.scheduling.domain.ActivityId;
import cat.salaq.booking.scheduling.domain.RuleViolationException;
import cat.salaq.booking.scheduling.domain.Session;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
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

    public ListSessionsService(SessionRepository sessions, ActivityRepository activities) {
        this.sessions = sessions;
        this.activities = activities;
    }

    /** Sessions starting in {@code [from, to)}, ordered by start time. */
    public List<SessionSummary> list(Instant from, Instant to) {
        if (!from.isBefore(to)) {
            throw new RuleViolationException("'from' must be before 'to'");
        }
        if (Duration.between(from, to).compareTo(MAX_RANGE) > 0) {
            throw new RuleViolationException("The range cannot exceed %d days".formatted(MAX_RANGE.toDays()));
        }

        List<Session> found = sessions.findStartingBetween(from, to);
        var activityIds = found.stream().map(Session::activityId).distinct().toList();
        Map<ActivityId, Activity> byId =
                activities.findAllById(activityIds).stream()
                        .collect(Collectors.toMap(Activity::id, Function.identity()));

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
                                        session.status()))
                .toList();
    }
}
