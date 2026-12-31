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

    /** All users ordered by e-mail, optionally only those with the given role. */
    public List<UserProfile> list(Role roleFilter) {
        return users.findAll().stream()
                .filter(user -> roleFilter == null || user.role() == roleFilter)
                .map(user -> new UserProfile(user.id().value(), user.email().value(), user.displayName(), user.phone(), user.role()))
                .toList();
    }
}
