package cat.salaq.booking.identity.application;

import cat.salaq.booking.identity.domain.Consent;
import cat.salaq.booking.identity.domain.Email;
import cat.salaq.booking.identity.domain.PasswordPolicy;
import cat.salaq.booking.identity.domain.RuleViolationException;
import cat.salaq.booking.identity.domain.User;
import cat.salaq.booking.identity.domain.UserId;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Use case: a person creates their own client account. */
@Service
public class RegisterUserService {

    /** Version of the privacy policy shown at sign-up; bump it when the text changes. */
    static final String CURRENT_POLICY_VERSION = "2026-12";

    private final UserRepository users;
    private final PasswordHasher hasher;
    private final Clock clock;
    private final EmailVerificationService verification;

    public RegisterUserService(UserRepository users, PasswordHasher hasher, Clock clock, EmailVerificationService verification) {
        this.users = users;
        this.hasher = hasher;
        this.clock = clock;
        this.verification = verification;
    }

    @Transactional
    public UserId register(RegisterUserCommand command) {
        if (!command.acceptsPrivacyPolicy()) {
            throw new RuleViolationException("You must accept the privacy policy to register");
        }
        var email = new Email(command.email());
        PasswordPolicy.check(command.password());
        if (users.existsByEmail(email)) {
            throw new EmailAlreadyRegisteredException();
        }

        var now = clock.instant();
        var user =
                User.register(
                        email,
                        command.firstName(),
                        command.lastName(),
                        command.phone(),
                        hasher.hash(command.password()),
                        new Consent(CURRENT_POLICY_VERSION, now),
                        now,
                        command.language());
        users.save(user);
        verification.issueFor(user);
        return user.id();
    }
}
