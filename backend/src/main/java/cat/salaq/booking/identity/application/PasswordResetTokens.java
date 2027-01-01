package cat.salaq.booking.identity.application;

import cat.salaq.booking.identity.domain.UserId;
import java.time.Instant;
import java.util.Optional;

/** Port: storage of password reset tokens (only their hashes). */
public interface PasswordResetTokens {

    record Stored(UserId userId, Instant expiresAt) {}

    void save(String tokenHash, UserId userId, Instant createdAt, Instant expiresAt);

    Optional<Stored> find(String tokenHash);

    void deleteAllFor(UserId userId);
}
