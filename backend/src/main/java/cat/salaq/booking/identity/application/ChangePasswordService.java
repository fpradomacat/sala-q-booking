package cat.salaq.booking.identity.application;

import cat.salaq.booking.identity.domain.PasswordPolicy;
import cat.salaq.booking.identity.domain.RuleViolationException;
import cat.salaq.booking.identity.domain.UserId;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Use case: a signed-in person chooses a new password. The current one is required, so a
 * stolen token alone cannot take the account over; wrong guesses share the login limiter.
 */
@Service
public class ChangePasswordService {

    private final UserRepository users;
    private final PasswordHasher hasher;
    private final LoginAttemptLimiter limiter;

    public ChangePasswordService(UserRepository users, PasswordHasher hasher, LoginAttemptLimiter limiter) {
        this.users = users;
        this.hasher = hasher;
        this.limiter = limiter;
    }

    @Transactional
    public void change(UserId id, String currentPassword, String newPassword) {
        var key = "password-change:" + id.value();
        limiter.checkAllowed(key);
        var user = users.findById(id).orElseThrow(() -> new NotFoundException("User not found"));
        if (!hasher.matches(String.valueOf(currentPassword), user.passwordHash())) {
            limiter.recordFailure(key);
            throw new RuleViolationException("The current password is not correct");
        }
        PasswordPolicy.check(newPassword);
        users.save(user.withPasswordHash(hasher.hash(newPassword)));
        limiter.recordSuccess(key);
    }
}
