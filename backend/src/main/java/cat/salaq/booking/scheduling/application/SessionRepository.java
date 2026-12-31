package cat.salaq.booking.scheduling.application;

import cat.salaq.booking.scheduling.domain.Session;
import java.time.Instant;
import java.util.List;

/** Port: how the application stores and finds sessions. */
public interface SessionRepository {

    void save(Session session);

    /** Sessions starting in {@code [from, to)}, ordered by start time. */
    List<Session> findStartingBetween(Instant from, Instant to);
}
