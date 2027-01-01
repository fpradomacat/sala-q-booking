package cat.salaq.booking.identity.application;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * Slows down password guessing: after {@value #MAX_FAILURES} wrong passwords for one e-mail
 * within {@code WINDOW}, that e-mail cannot try again for {@code LOCK}. Unknown e-mails are
 * counted too, so the limit does not reveal which accounts exist. The counters live in memory
 * (one instance; a restart clears them), see ADR-0009 for the trade-offs.
 */
@Component
public class LoginAttemptLimiter {

    static final int MAX_FAILURES = 5;
    static final Duration WINDOW = Duration.ofMinutes(15);
    static final Duration LOCK = Duration.ofMinutes(15);
    private static final int PRUNE_ABOVE = 10_000;

    private record Attempts(int failures, Instant windowStart, Instant lockedUntil) {}

    private final Map<String, Attempts> attempts = new ConcurrentHashMap<>();
    private final Clock clock;

    public LoginAttemptLimiter(Clock clock) {
        this.clock = clock;
    }

    /** @throws TooManyAttemptsException while the e-mail is locked */
    public void checkAllowed(String email) {
        var entry = attempts.get(key(email));
        var now = clock.instant();
        if (entry != null && entry.lockedUntil() != null && entry.lockedUntil().isAfter(now)) {
            throw new TooManyAttemptsException(Duration.between(now, entry.lockedUntil()).toSeconds() + 1);
        }
    }

    public void recordFailure(String email) {
        var now = clock.instant();
        if (attempts.size() > PRUNE_ABOVE) {
            attempts.values().removeIf(a -> isStale(a, now));
        }
        attempts.merge(
                key(email),
                new Attempts(1, now, null),
                (old, fresh) -> {
                    if (isStale(old, now)) {
                        return fresh;
                    }
                    int failures = old.failures() + 1;
                    return new Attempts(failures, old.windowStart(), failures >= MAX_FAILURES ? now.plus(LOCK) : null);
                });
    }

    public void recordSuccess(String email) {
        attempts.remove(key(email));
    }

    private static boolean isStale(Attempts a, Instant now) {
        boolean lockOver = a.lockedUntil() == null || !a.lockedUntil().isAfter(now);
        return lockOver && a.windowStart().plus(WINDOW).isBefore(now);
    }

    private static String key(String email) {
        return email == null ? "" : email.strip().toLowerCase(java.util.Locale.ROOT);
    }
}
