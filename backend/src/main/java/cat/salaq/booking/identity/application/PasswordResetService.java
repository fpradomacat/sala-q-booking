package cat.salaq.booking.identity.application;

import cat.salaq.booking.identity.PasswordResetRequested;
import cat.salaq.booking.identity.domain.Email;
import cat.salaq.booking.identity.domain.PasswordPolicy;
import cat.salaq.booking.identity.domain.RuleViolationException;
import java.time.Clock;
import java.time.Duration;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Use cases of "I forgot my password": ask for a link by e-mail, then choose a new password with
 * it. Asking never reveals whether the address has an account.
 */
@Service
public class PasswordResetService {

    static final Duration VALID_FOR = Duration.ofHours(1);

    private final PasswordResetTokens tokens;
    private final UserRepository users;
    private final PasswordHasher hasher;
    private final LoginAttemptLimiter limiter;
    private final ApplicationEventPublisher events;
    private final Clock clock;
    private final RefreshTokens refreshTokens;

    public PasswordResetService(
            PasswordResetTokens tokens,
            UserRepository users,
            PasswordHasher hasher,
            LoginAttemptLimiter limiter,
            ApplicationEventPublisher events,
            Clock clock,
            RefreshTokens refreshTokens) {
        this.refreshTokens = refreshTokens;
        this.tokens = tokens;
        this.users = users;
        this.hasher = hasher;
        this.limiter = limiter;
        this.events = events;
        this.clock = clock;
    }

    /**
     * Sends a reset link when the address belongs to an account; does nothing visible otherwise.
     * Requests for the same address are limited like failed logins (5 per 15 minutes).
     *
     * @throws TooManyAttemptsException when the address asked too often, known account or not
     */
    @Transactional
    public void request(String rawEmail) {
        var key = "password-reset:" + String.valueOf(rawEmail).strip().toLowerCase();
        limiter.checkAllowed(key);
        limiter.recordFailure(key);
        findUser(rawEmail).ifPresent(user -> {
            var token = TokenSecrets.generate();
            var now = clock.instant();
            tokens.deleteAllFor(user.id());
            tokens.save(TokenSecrets.hash(token), user.id(), now, now.plus(VALID_FOR));
            events.publishEvent(
                    new PasswordResetRequested(user.id().value(), user.email().value(), user.firstName(), user.language(), token));
        });
    }

    /**
     * Sets the new password. Following the link also proves the address is theirs, so the account
     * becomes verified.
     *
     * @throws InvalidVerificationTokenException when the link is unknown, used or expired
     * @throws RuleViolationException when the new password is too weak (the link stays valid)
     */
    @Transactional
    public void reset(String token, String newPassword) {
        var stored =
                tokens.find(TokenSecrets.hash(token == null ? "" : token.strip()))
                        .filter(t -> t.expiresAt().isAfter(clock.instant()))
                        .orElseThrow(InvalidVerificationTokenException::new);
        var user = users.findById(stored.userId()).orElseThrow(InvalidVerificationTokenException::new);
        PasswordPolicy.check(newPassword);
        users.save(user.withPasswordHash(hasher.hash(newPassword)).verified());
        tokens.deleteAllFor(user.id());
        // Whoever had the old password may be signed in somewhere: all devices start again.
        refreshTokens.deleteAllFor(user.id());
    }

    private java.util.Optional<cat.salaq.booking.identity.domain.User> findUser(String rawEmail) {
        try {
            return users.findByEmail(new Email(rawEmail));
        } catch (RuleViolationException | NullPointerException malformed) {
            return java.util.Optional.empty();
        }
    }
}
