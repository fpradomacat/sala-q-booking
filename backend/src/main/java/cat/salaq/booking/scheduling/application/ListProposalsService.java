package cat.salaq.booking.scheduling.application;

import cat.salaq.booking.identity.UserDirectory;
import cat.salaq.booking.identity.UserSummary;
import cat.salaq.booking.scheduling.domain.Activity;
import cat.salaq.booking.scheduling.domain.ActivityId;
import cat.salaq.booking.scheduling.domain.Session;
import cat.salaq.booking.scheduling.domain.SessionStatus;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Use case: the proposals waiting for an administrator, and an instructor's own proposals. */
@Service
@Transactional(readOnly = true)
public class ListProposalsService {

    private final SessionRepository sessions;
    private final ActivityRepository activities;
    private final UserDirectory users;
    private final Clock clock;
    private final SeriesRegistry series;

    public ListProposalsService(
            SessionRepository sessions, ActivityRepository activities, UserDirectory users, Clock clock, SeriesRegistry series) {
        this.series = series;
        this.sessions = sessions;
        this.activities = activities;
        this.users = users;
        this.clock = clock;
    }

    /** Everything pending, soonest first. */
    public List<ProposalSummary> pending() {
        return summarise(sessions.findByStatus(SessionStatus.PENDING_APPROVAL, clock.instant()));
    }

    /** What this instructor proposed that is still pending or was rejected. */
    public List<ProposalSummary> ofInstructor(UUID instructorId) {
        return summarise(sessions.findProposedBy(instructorId, clock.instant()));
    }

    private List<ProposalSummary> summarise(List<Session> found) {
        Map<ActivityId, Activity> byId =
                activities.findAllById(found.stream().map(Session::activityId).distinct().toList()).stream()
                        .collect(Collectors.toMap(Activity::id, Function.identity()));
        Map<UUID, String> names =
                users.summaries(found.stream().map(Session::instructorId).distinct().toList()).stream()
                        .collect(Collectors.toMap(UserSummary::id, UserSummary::displayName));
        return found.stream()
                .map(
                        s ->
                                new ProposalSummary(
                                        s.id(),
                                        s.seriesId(),
                                        byId.get(s.activityId()).name(),
                                        s.instructorId(),
                                        names.get(s.instructorId()),
                                        s.startsAt(),
                                        s.endsAt(),
                                        s.capacity(),
                                        s.status(),
                                        s.instructions(),
                                        s.rejectionReason(),
                                        kindOf(s),
                                        openEnded(s)))
                .toList();
    }

    private cat.salaq.booking.scheduling.domain.Recurrence.Kind kindOf(Session s) {
        return s.seriesId() == null
                ? cat.salaq.booking.scheduling.domain.Recurrence.Kind.ONCE
                : series.find(s.seriesId()).map(SeriesRegistry.Info::kind).orElse(cat.salaq.booking.scheduling.domain.Recurrence.Kind.WEEKLY);
    }

    private boolean openEnded(Session s) {
        return s.seriesId() != null && series.find(s.seriesId()).map(SeriesRegistry.Info::openEnded).orElse(false);
    }
}
