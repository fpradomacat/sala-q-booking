package cat.salaq.booking.identity.application;

import cat.salaq.booking.identity.domain.Email;
import cat.salaq.booking.identity.domain.PasswordPolicy;
import cat.salaq.booking.identity.domain.Role;
import cat.salaq.booking.identity.domain.User;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Use case: make sure the very first administrator exists. */
@Service
public class BootstrapAdminService {

    private final UserRepository users;
    private final PasswordHasher hasher;
    private final Clock clock;

    public BootstrapAdminService(UserRepository users, PasswordHasher hasher, Clock clock) {
        this.users = users;
        this.hasher = hasher;
        this.clock = clock;
    }

    /** Creates an admin only if none exists yet; safe to call on every start. */
    @Transactional
    public void ensureAdmin(String rawEmail, String rawPassword) {
        if (users.existsByRole(Role.ADMIN)) {
            return;
        }
        var email = new Email(rawEmail);
        PasswordPolicy.check(rawPassword);
        users.save(User.admin(email, "Administrator", "Sala Q", hasher.hash(rawPassword), clock.instant()));
    }
}
