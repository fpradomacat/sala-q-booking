package cat.salaq.booking.identity.application;

import cat.salaq.booking.identity.domain.UserId;
import java.time.Instant;
import java.util.Optional;

/** Port: storage of refresh tokens (only their hashes). */
public interface RefreshTokens {

    record Stored(UserId userId, Instant expiresAt, Instant replacedAt) {}

    void save(String tokenHash, UserId userId, Instant createdAt, Instant expiresAt);

    Optional<Stored> find(String tokenHash);

    /** Marks the token as used; false when somebody else already did (so only one caller wins). */
    boolean markReplaced(String tokenHash, Instant at);

    void delete(String tokenHash);

    void deleteAllFor(UserId userId);

    /** Forgets tokens that expired before {@code instant}. */
    void deleteExpiredBefore(Instant instant);
}
