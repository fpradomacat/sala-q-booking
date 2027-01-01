package cat.salaq.booking.identity.application;

import cat.salaq.booking.identity.EmailVerificationRequested;
import cat.salaq.booking.identity.domain.User;
import cat.salaq.booking.identity.domain.UserId;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.util.Base64;
import java.util.HexFormat;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Use cases around proving ownership of an e-mail address. */
@Service
public class EmailVerificationService {

    static final Duration VALID_FOR = Duration.ofHours(24);
    static final Duration RESEND_EVERY = Duration.ofSeconds(60);

    private final SecureRandom random = new SecureRandom();
    private final VerificationTokens tokens;
    private final UserRepository users;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public EmailVerificationService(
            VerificationTokens tokens, UserRepository users, ApplicationEventPublisher events, Clock clock) {
        this.tokens = tokens;
        this.users = users;
        this.events = events;
        this.clock = clock;
    }

    /** Creates a token for the user and asks for the e-mail with the link to be sent. */
    @Transactional
    public void issueFor(User user) {
        var secret = new byte[32];
        random.nextBytes(secret);
        var token = Base64.getUrlEncoder().withoutPadding().encodeToString(secret);
        var now = clock.instant();
        tokens.save(hash(token), user.id(), now, now.plus(VALID_FOR));
        events.publishEvent(
                new EmailVerificationRequested(user.id().value(), user.email().value(), user.displayName(), token));
    }

    /** @throws InvalidVerificationTokenException when the link is unknown, used or expired */
    @Transactional
    public void verify(String token) {
        var stored =
                tokens.find(hash(token == null ? "" : token.strip()))
                        .filter(t -> t.expiresAt().isAfter(clock.instant()))
                        .orElseThrow(InvalidVerificationTokenException::new);
        var user = users.findById(stored.userId()).orElseThrow(InvalidVerificationTokenException::new);
        users.save(user.verified());
        tokens.deleteAllFor(user.id());
    }

    /** Sends a fresh link to a signed-in person who has not verified yet; at most one a minute. */
    @Transactional
    public void resend(UserId userId) {
        var user = users.findById(userId).orElseThrow(() -> new NotFoundException("User not found"));
        if (user.emailVerified()) {
            return;
        }
        var now = clock.instant();
        tokens.latestCreatedAt(userId)
                .filter(last -> last.plus(RESEND_EVERY).isAfter(now))
                .ifPresent(
                        last -> {
                            throw new TooManyAttemptsException(Duration.between(now, last.plus(RESEND_EVERY)).toSeconds() + 1);
                        });
        tokens.deleteAllFor(userId);
        issueFor(user);
    }

    private static String hash(String token) {
        try {
            var digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
