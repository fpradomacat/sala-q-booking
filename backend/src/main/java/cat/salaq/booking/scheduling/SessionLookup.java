package cat.salaq.booking.scheduling;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Public API of the scheduling module: what other modules may ask about a session. */
public interface SessionLookup {

    Optional<SessionInfo> find(UUID sessionId);

    /** @param instructions special indications for the people who book; {@code null} when none */
    record SessionInfo(String activityName, Instant startsAt, String instructions) {

        public SessionInfo(String activityName, Instant startsAt) {
            this(activityName, startsAt, null);
        }
    }
}
