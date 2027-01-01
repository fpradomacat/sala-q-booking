package cat.salaq.booking.scheduling.application;

import cat.salaq.booking.scheduling.ProposalResolved;
import cat.salaq.booking.scheduling.SessionScheduled;
import cat.salaq.booking.scheduling.domain.Session;
import cat.salaq.booking.scheduling.domain.SessionId;
import java.time.Clock;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Use case: decide a proposal. A series is decided as one: confirming or rejecting any of its
 * pending sessions applies to all of them, so nobody is left with half a series.
 */
@Service
public class ResolveProposalService {

    private final SessionRepository sessions;
    private final ActivityRepository activities;
    private final RoomRepository rooms;
    private final ApplicationEventPublisher events;
    private final Clock clock;
    private final SeriesRegistry series;

    public ResolveProposalService(
            SessionRepository sessions,
            ActivityRepository activities,
            RoomRepository rooms,
            ApplicationEventPublisher events,
            Clock clock,
            SeriesRegistry series) {
        this.series = series;
        this.sessions = sessions;
        this.activities = activities;
        this.rooms = rooms;
        this.events = events;
        this.clock = clock;
    }

    /** Makes the proposal public and opens it for booking. */
    @Transactional
    public void confirm(SessionId id) {
        var pending = pendingWith(id);
        var now = clock.instant();
        var confirmed = pending.stream().map(s -> s.confirm(now)).toList();
        var room = rooms.findById(confirmed.getFirst().roomId()).orElseThrow(() -> new NotFoundException("Room not found"));
        sessions.saveAll(confirmed);
        confirmed.forEach(
                s ->
                        events.publishEvent(
                                new SessionScheduled(
                                        s.id().value(), s.instructorId(), s.startsAt(), s.capacity(), room.maxCapacity())));
        announce(confirmed, true, null);
    }

    /** Turns the proposal down; the reason reaches the instructor. */
    @Transactional
    public void reject(SessionId id, String reason) {
        var rejected = pendingWith(id).stream().map(s -> s.reject(reason)).toList();
        sessions.saveAll(rejected);
        announce(rejected, false, rejected.getFirst().rejectionReason());
    }

    /** The instructor takes their own proposal back (the whole series). Nobody is told. */
    @Transactional
    public void withdraw(SessionId id, Requester requester) {
        var pending = pendingWith(id);
        if (!requester.mayRun(pending.getFirst().instructorId())) {
            throw new ForbiddenException("Only an admin or the proposing instructor can withdraw a proposal");
        }
        var now = clock.instant();
        sessions.saveAll(pending.stream().map(s -> s.cancel(now)).toList());
    }

    private List<Session> pendingWith(SessionId id) {
        var session = sessions.findById(id).orElseThrow(() -> new NotFoundException("Session not found"));
        var group = session.seriesId() == null ? List.of(session) : sessions.findPendingInSeries(session.seriesId());
        if (group.isEmpty() || group.getFirst().status() != cat.salaq.booking.scheduling.domain.SessionStatus.PENDING_APPROVAL) {
            throw new cat.salaq.booking.scheduling.domain.RuleViolationException("The session is not waiting for approval");
        }
        return group;
    }

    private void announce(List<Session> decided, boolean confirmed, String reason) {
        var first = decided.getFirst();
        var activity = activities.findById(first.activityId()).orElseThrow(() -> new NotFoundException("Activity not found"));
        events.publishEvent(
                new ProposalResolved(
                        first.instructorId(),
                        activity.name(),
                        decided.stream().map(Session::startsAt).toList(),
                        confirmed,
                        reason,
                        first.seriesId() != null && series.find(first.seriesId()).map(SeriesRegistry.Info::openEnded).orElse(false),
                        first.duration()));
    }
}
