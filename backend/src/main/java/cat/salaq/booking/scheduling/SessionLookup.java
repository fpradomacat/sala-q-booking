package cat.salaq.booking.scheduling;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Public API of the scheduling module: what other modules may ask about a session. */
public interface SessionLookup {

    Optional<SessionInfo> find(UUID sessionId);

    record SessionInfo(String activityName, Instant startsAt) {}
}
