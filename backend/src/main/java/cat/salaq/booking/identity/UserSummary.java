package cat.salaq.booking.identity;

import java.util.UUID;

/**
 * What other modules may know about a person: who they are, nothing secret. {@code photoVersion} is
 * set when the person has a profile photo and changes when it is replaced; {@code firstName} is how
 * to address them and {@code language} (ca or es) the one to write to them in.
 */
public record UserSummary(UUID id, String displayName, String email, Long photoVersion, String firstName, String language) {

    public UserSummary(UUID id, String displayName, String email, Long photoVersion, String firstName) {
        this(id, displayName, email, photoVersion, firstName, "ca");
    }

    public UserSummary(UUID id, String displayName, String email, Long photoVersion) {
        this(id, displayName, email, photoVersion, displayName == null ? "" : displayName.split("\\s+")[0]);
    }

    public UserSummary(UUID id, String displayName, String email) {
        this(id, displayName, email, null);
    }
}
