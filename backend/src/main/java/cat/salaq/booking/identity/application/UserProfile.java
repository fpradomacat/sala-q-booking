package cat.salaq.booking.identity.application;

import cat.salaq.booking.identity.domain.Role;
import java.util.UUID;

/** What a user may see about themselves. Never includes the password hash. */
public record UserProfile(UUID id, String email, String firstName, String lastName, String displayName, String phone, Role role, boolean emailVerified, Long photoVersion, String language) {

    public UserProfile(UUID id, String email, String firstName, String lastName, String displayName, String phone, Role role, boolean emailVerified) {
        this(id, email, firstName, lastName, displayName, phone, role, emailVerified, null, "ca");
    }
}
