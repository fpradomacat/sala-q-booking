package cat.salaq.booking.scheduling.application;

import cat.salaq.booking.scheduling.domain.ActivityId;
import cat.salaq.booking.scheduling.domain.Session;
import cat.salaq.booking.scheduling.domain.SessionId;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Port: how the application stores and finds sessions. */
public interface SessionRepository {

    void save(Session session);

    /** Saves all or none, and reports a clash with an existing session before returning. */
    void saveAll(java.util.Collection<Session> sessions);

    /**
     * Live (not cancelled) sessions that overlap {@code [from, to)} and either use the room or
     * are led by the instructor.
     */
    List<Session> findLiveOverlapping(
            cat.salaq.booking.scheduling.domain.RoomId room, java.util.UUID instructorId, Instant from, Instant to);

    /** Sessions in this status starting at or after {@code from}, in order. */
    List<Session> findByStatus(cat.salaq.booking.scheduling.domain.SessionStatus status, Instant from);

    /** Proposals of an instructor that are pending or were rejected, starting at or after {@code from}. */
    List<Session> findProposedBy(java.util.UUID instructorId, Instant from);

    /** The pending sessions of a series, in order. */
    List<Session> findPendingInSeries(java.util.UUID seriesId);

    /** Live sessions of the series starting at or after {@code from}, in order. */
    List<Session> findLiveInSeriesFrom(java.util.UUID seriesId, Instant from);

    /** The latest session of the series, whatever its status. */
    Optional<Session> findLastInSeries(java.util.UUID seriesId);

    Optional<Session> findById(SessionId id);

    /** Sessions starting in {@code [from, to)}, ordered by start time. */
    List<Session> findStartingBetween(Instant from, Instant to);

    /**
     * Scheduled sessions starting at {@code from} or later, soonest first, one page of them.
     *
     * @param instructorId only the sessions this person leads; {@code null} for every session
     * @param activityIds only sessions of these activities; {@code null} for every activity
     */
    Paged<Session> findUpcoming(
            Instant from, java.util.UUID instructorId, java.util.Collection<ActivityId> activityIds, int page, int size);

    /** Whether any session, past or cancelled included, was ever scheduled for the activity. */
    boolean existsForActivity(cat.salaq.booking.scheduling.domain.ActivityId activityId);
}
