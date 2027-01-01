package cat.salaq.booking.identity.application;

import cat.salaq.booking.identity.domain.Email;
import cat.salaq.booking.identity.domain.RuleViolationException;
import cat.salaq.booking.identity.domain.User;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Use case: exchange an e-mail and password for an access token. */
@Service
public class LoginService {

    private final UserRepository users;
    private final PasswordHasher hasher;
    private final AccessTokenIssuer tokens;
    private final LoginAttemptLimiter limiter;
    /** Compared against when the e-mail is unknown, so both failures take similar time. */
    private final String decoyHash;

    public LoginService(UserRepository users, PasswordHasher hasher, AccessTokenIssuer tokens, LoginAttemptLimiter limiter) {
        this.users = users;
        this.hasher = hasher;
        this.tokens = tokens;
        this.limiter = limiter;
        this.decoyHash = hasher.hash("decoy-password-never-matches");
    }

    @Transactional(readOnly = true)
    public AccessToken login(LoginCommand command) {
        limiter.checkAllowed(command.email());
        Optional<User> found = findUser(command.email());
        String hash = found.map(User::passwordHash).orElse(decoyHash);
        boolean passwordMatches = hasher.matches(String.valueOf(command.password()), hash);

        if (found.isEmpty() || !passwordMatches) {
            limiter.recordFailure(command.email());
            throw new InvalidCredentialsException();
        }
        limiter.recordSuccess(command.email());
        return tokens.issue(found.get());
    }

    private Optional<User> findUser(String rawEmail) {
        try {
            return users.findByEmail(new Email(rawEmail));
        } catch (RuleViolationException | NullPointerException malformed) {
            return Optional.empty();
        }
    }
}
