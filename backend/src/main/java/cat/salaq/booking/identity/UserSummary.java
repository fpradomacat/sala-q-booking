package cat.salaq.booking.identity;

import java.util.UUID;

/**
 * What other modules may know about a person: who they are, nothing secret. {@code photoVersion} is
 * set when the person has a profile photo and changes when it is replaced; {@code firstName} is how
 * to address them.
 */
public record UserSummary(UUID id, String displayName, String email, Long photoVersion, String firstName) {

    public UserSummary(UUID id, String displayName, String email, Long photoVersion) {
        this(id, displayName, email, photoVersion, displayName == null ? "" : displayName.split("\\s+")[0]);
    }

    public UserSummary(UUID id, String displayName, String email) {
        this(id, displayName, email, null);
    }
}
