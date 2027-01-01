package cat.salaq.booking.identity.application;

import cat.salaq.booking.identity.domain.UserId;
import java.time.Instant;
import java.util.Optional;

/** Port: storage of e-mail verification tokens (only their hashes). */
public interface VerificationTokens {

    record Stored(UserId userId, Instant createdAt, Instant expiresAt) {}

    void save(String tokenHash, UserId userId, Instant createdAt, Instant expiresAt);

    Optional<Stored> find(String tokenHash);

    /** The most recent token issued to the user, if any. */
    Optional<Instant> latestCreatedAt(UserId userId);

    void deleteAllFor(UserId userId);
}
