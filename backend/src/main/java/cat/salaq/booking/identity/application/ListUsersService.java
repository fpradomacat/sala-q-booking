package cat.salaq.booking.identity.application;

import cat.salaq.booking.identity.domain.Role;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Use case: an admin looks up the people with an account. */
@Service
@Transactional(readOnly = true)
public class ListUsersService {

    private final UserRepository users;

    public ListUsersService(UserRepository users) {
        this.users = users;
    }

    /** Largest page an admin can ask for: lists must stay small however many people register. */
    public static final int MAX_RESULTS = 50;

    /**
     * People matching {@code text} in name or e-mail, optionally of one role, ordered by e-mail.
     * At most {@code limit} (capped at {@link #MAX_RESULTS}).
     */
    public List<UserProfile> list(Role roleFilter, String text, int limit) {
        int capped = Math.max(1, Math.min(limit, MAX_RESULTS));
        return users.search(text, roleFilter, capped).stream()
                .map(user -> new UserProfile(user.id().value(), user.email().value(), user.firstName(), user.lastName(), user.displayName(), user.phone(), user.role(), user.emailVerified(), null, user.language()))
                .toList();
    }
}
