package cat.salaq.booking.identity.application;

import cat.salaq.booking.identity.domain.UserId;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.annotation.Transactional;

/**
 * Use cases of staying signed in: a refresh token is issued at sign-in and exchanged for a new
 * access token (and a new refresh token) while the person keeps using the app. Each refresh token
 * works once; presenting a used one again means it may have been stolen, so every session of that
 * person is ended (unless it is a double click within a few seconds).
 */
public class RefreshSessionService {

    private static final Logger log = LoggerFactory.getLogger(RefreshSessionService.class);
    /** Two tabs or a retried request may present the same token at nearly the same time. */
    static final Duration GRACE = Duration.ofSeconds(10);

    /** The new access token and the refresh token that replaces the one used. */
    public record Refreshed(AccessToken access, String refreshToken) {}

    private final RefreshTokens tokens;
    private final UserRepository users;
    private final AccessTokenIssuer issuer;
    private final Clock clock;
    private final Duration ttl;

    public RefreshSessionService(RefreshTokens tokens, UserRepository users, AccessTokenIssuer issuer, Clock clock, Duration ttl) {
        this.tokens = tokens;
        this.users = users;
        this.issuer = issuer;
        this.clock = clock;
        this.ttl = ttl;
    }

    public Duration lifetime() {
        return ttl;
    }

    /** A new refresh token for somebody who has just signed in; returns the secret to hand out. */
    @Transactional
    public String start(UserId userId) {
        var now = clock.instant();
        tokens.deleteExpiredBefore(now);
        return issue(userId, now);
    }

    @Transactional(noRollbackFor = InvalidRefreshTokenException.class)
    public Refreshed refresh(String presented) {
        if (presented == null || presented.isBlank()) {
            throw new InvalidRefreshTokenException();
        }
        var hash = TokenSecrets.hash(presented);
        var now = clock.instant();
        var stored = tokens.find(hash).orElseThrow(InvalidRefreshTokenException::new);
        if (!stored.expiresAt().isAfter(now)) {
            tokens.delete(hash);
            throw new InvalidRefreshTokenException();
        }
        if (stored.replacedAt() != null || !tokens.markReplaced(hash, now)) {
            rejectReuse(hash, stored, now);
        }
        var user = users.findById(stored.userId()).orElseThrow(InvalidRefreshTokenException::new);
        return new Refreshed(issuer.issue(user), issue(user.id(), now));
    }

    /** Signing out: this token stops working. Unknown tokens are ignored. */
    @Transactional
    public void end(String presented) {
        if (presented != null && !presented.isBlank()) {
            tokens.delete(TokenSecrets.hash(presented));
        }
    }

    /** Every device of the person must sign in again (after a password change, for example). */
    @Transactional
    public void endAll(UserId userId) {
        tokens.deleteAllFor(userId);
    }

    private void rejectReuse(String hash, RefreshTokens.Stored stored, Instant now) {
        var usedAt = stored.replacedAt();
        if (usedAt == null || usedAt.plus(GRACE).isBefore(now)) {
            log.warn("A used refresh token was presented again; ending every session of user {}", stored.userId().value());
            tokens.deleteAllFor(stored.userId());
        }
        throw new InvalidRefreshTokenException();
    }

    private String issue(UserId userId, Instant now) {
        var secret = TokenSecrets.generate();
        tokens.save(TokenSecrets.hash(secret), userId, now, now.plus(ttl));
        return secret;
    }
}
