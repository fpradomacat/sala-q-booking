package cat.salaq.booking.scheduling.application;

import cat.salaq.booking.scheduling.domain.Session;
import cat.salaq.booking.scheduling.domain.SessionId;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Port: how the application stores and finds sessions. */
public interface SessionRepository {

    void save(Session session);

    Optional<Session> findById(SessionId id);

    /** Sessions starting in {@code [from, to)}, ordered by start time. */
    List<Session> findStartingBetween(Instant from, Instant to);

    /** Whether any session, past or cancelled included, was ever scheduled for the activity. */
    boolean existsForActivity(cat.salaq.booking.scheduling.domain.ActivityId activityId);
}
