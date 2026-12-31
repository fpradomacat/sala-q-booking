package cat.salaq.booking.identity;

import java.util.UUID;

/**
 * Public API of the identity module: what other modules may ask about users.
 * Everything outside this package is internal to identity.
 */
public interface UserDirectory {

    /** True when the user exists and may lead sessions (an instructor or an admin). */
    boolean canLeadSessions(UUID userId);
}
