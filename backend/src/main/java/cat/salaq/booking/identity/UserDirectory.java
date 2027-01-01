package cat.salaq.booking.identity;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Public API of the identity module: what other modules may ask about users.
 * Everything outside this package is internal to identity.
 */
public interface UserDirectory {

    /** True when the user exists and may lead sessions (an instructor or an admin). */
    boolean canLeadSessions(UUID userId);

    /** True when the user exists and has confirmed their e-mail address (or never needed to). */
    boolean isEmailVerified(UUID userId);

    /** The administrators, who review what instructors propose. */
    default List<UserSummary> administrators() {
        return List.of();
    }

    /** The people with these ids; unknown ids are left out. */
    List<UserSummary> summaries(Collection<UUID> userIds);
}
