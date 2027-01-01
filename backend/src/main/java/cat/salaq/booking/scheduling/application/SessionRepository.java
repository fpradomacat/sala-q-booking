package cat.salaq.booking.scheduling.application;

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

    /** Live sessions of the series starting at or after {@code from}, in order. */
    List<Session> findLiveInSeriesFrom(java.util.UUID seriesId, Instant from);

    Optional<Session> findById(SessionId id);

    /** Sessions starting in {@code [from, to)}, ordered by start time. */
    List<Session> findStartingBetween(Instant from, Instant to);

    /** Whether any session, past or cancelled included, was ever scheduled for the activity. */
    boolean existsForActivity(cat.salaq.booking.scheduling.domain.ActivityId activityId);
}
