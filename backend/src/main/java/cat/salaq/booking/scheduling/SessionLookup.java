package cat.salaq.booking.scheduling;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Public API of the scheduling module: what other modules may ask about a session. */
public interface SessionLookup {

    Optional<SessionInfo> find(UUID sessionId);

    /**
     * @param instructions special indications for the people who book; {@code null} when none
     * @param endsAt when the session ends (the start when it is not known)
     */
    record SessionInfo(String activityName, Instant startsAt, String instructions, Instant endsAt) {

        public SessionInfo(String activityName, Instant startsAt, String instructions) {
            this(activityName, startsAt, instructions, startsAt);
        }

        public SessionInfo(String activityName, Instant startsAt) {
            this(activityName, startsAt, null);
        }
    }
}
