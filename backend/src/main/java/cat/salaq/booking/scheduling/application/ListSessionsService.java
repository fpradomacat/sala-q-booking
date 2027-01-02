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
    static final int MAX_PAGE_SIZE = 100;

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
        return summarise(found);
    }

    /**
     * What is coming up, a page at a time: every session for an administrator, only the ones they
     * lead for an instructor. Anybody else may not ask.
     */
    public Paged<SessionSummary> upcoming(Instant from, Requester requester, String search, int page, int size) {
        if (!requester.admin() && !requester.instructor()) {
            throw new ForbiddenException("Only administrators and instructors have an agenda");
        }
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new RuleViolationException("The page must be 0 or more and its size between 1 and %d".formatted(MAX_PAGE_SIZE));
        }
        var matching = activitiesNamed(search);
        if (matching != null && matching.isEmpty()) {
            return new Paged<>(List.of(), page, size, 0);
        }
        var found = sessions.findUpcoming(from, requester.admin() ? null : requester.userId(), matching, page, size);
        var summaries = summarise(found.items());
        return new Paged<>(summaries, found.page(), found.size(), found.total());
    }

    /** The activities whose name contains the text (ignoring case and accents); {@code null} when nothing was typed. */
    private List<ActivityId> activitiesNamed(String search) {
        if (search == null || search.isBlank()) {
            return null;
        }
        var wanted = fold(search);
        return activities.findAll().stream().filter(a -> fold(a.name()).contains(wanted)).map(Activity::id).toList();
    }

    private static String fold(String text) {
        return java.text.Normalizer.normalize(text.strip(), java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(java.util.Locale.ROOT);
    }

    private List<SessionSummary> summarise(List<Session> found) {
        var activityIds = found.stream().map(Session::activityId).distinct().toList();
        Map<ActivityId, Activity> byId =
                activities.findAllById(activityIds).stream()
                        .collect(Collectors.toMap(Activity::id, Function.identity()));

        Map<UUID, UserSummary> names =
                users.summaries(found.stream().map(Session::instructorId).distinct().toList()).stream()
                        .collect(Collectors.toMap(UserSummary::id, Function.identity()));

        var photoVersions = activityPhotos.versions(found.stream().map(x -> x.activityId()).distinct().toList());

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
                                        photoVersions.get(session.activityId())))
                .toList();
    }

    private static String nameOf(UserSummary person) {
        return person == null ? null : person.displayName();
    }
}
