package cat.salaq.booking.identity.application;

import cat.salaq.booking.identity.domain.Email;
import cat.salaq.booking.identity.domain.PasswordPolicy;
import cat.salaq.booking.identity.domain.Role;
import cat.salaq.booking.identity.domain.User;
import cat.salaq.booking.identity.domain.UserId;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Use case: an administrator creates an account for somebody (a client who does not want to
 * sign up, a new instructor). The e-mail counts as verified: the administrator vouches for it.
 */
@Service
public class CreateUserByAdminService {

    private final UserRepository users;
    private final PasswordHasher hasher;
    private final Clock clock;

    public CreateUserByAdminService(UserRepository users, PasswordHasher hasher, Clock clock) {
        this.users = users;
        this.hasher = hasher;
        this.clock = clock;
    }

    @Transactional
    public UserId create(String rawEmail, String firstName, String lastName, String phone, String password, Role role) {
        var email = new Email(rawEmail);
        PasswordPolicy.check(password);
        if (users.existsByEmail(email)) {
            throw new EmailAlreadyRegisteredException();
        }
        var user = User.createdByAdmin(email, firstName, lastName, phone, hasher.hash(password), role, clock.instant());
        users.save(user);
        return user.id();
    }
}
