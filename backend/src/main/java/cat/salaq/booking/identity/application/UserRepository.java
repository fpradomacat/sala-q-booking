package cat.salaq.booking.identity.application;

import cat.salaq.booking.identity.domain.Email;
import cat.salaq.booking.identity.domain.Role;
import cat.salaq.booking.identity.domain.User;
import cat.salaq.booking.identity.domain.UserId;
import java.util.List;
import java.util.Optional;

/** Port: how the application stores and finds users. */
public interface UserRepository {

    /** @throws EmailAlreadyRegisteredException if the e-mail is already taken */
    void save(User user);

    Optional<User> findById(UserId id);

    Optional<User> findByEmail(Email email);

    boolean existsByEmail(Email email);

    boolean existsByRole(Role role);

    /**
     * Users whose name or e-mail contains {@code text} (case-insensitive; blank matches all),
     * optionally only with the given role, ordered by e-mail and capped at {@code limit}.
     */
    List<User> search(String text, Role role, int limit);
}
