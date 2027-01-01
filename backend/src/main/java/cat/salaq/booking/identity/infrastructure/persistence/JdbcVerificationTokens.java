package cat.salaq.booking.identity.infrastructure.persistence;

import cat.salaq.booking.identity.application.VerificationTokens;
import cat.salaq.booking.identity.domain.UserId;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Adapter: verification tokens in a plain table (no entity needed for four columns). */
@Repository
class JdbcVerificationTokens implements VerificationTokens {

    private final JdbcClient jdbc;

    JdbcVerificationTokens(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void save(String tokenHash, UserId userId, Instant createdAt, Instant expiresAt) {
        jdbc.sql("INSERT INTO email_verification_token (token_hash, user_id, created_at, expires_at) VALUES (?, ?, ?, ?)")
                .params(tokenHash, userId.value(), Timestamp.from(createdAt), Timestamp.from(expiresAt))
                .update();
    }

    @Override
    public Optional<Stored> find(String tokenHash) {
        return jdbc.sql("SELECT user_id, created_at, expires_at FROM email_verification_token WHERE token_hash = ?")
                .param(tokenHash)
                .query(
                        (rs, row) ->
                                new Stored(
                                        new UserId(rs.getObject("user_id", UUID.class)),
                                        rs.getTimestamp("created_at").toInstant(),
                                        rs.getTimestamp("expires_at").toInstant()))
                .optional();
    }

    @Override
    public Optional<Instant> latestCreatedAt(UserId userId) {
        return jdbc.sql("SELECT max(created_at) FROM email_verification_token WHERE user_id = ?")
                .param(userId.value())
                .query((rs, row) -> Optional.ofNullable(rs.getTimestamp(1)).map(Timestamp::toInstant))
                .single();
    }

    @Override
    public void deleteAllFor(UserId userId) {
        jdbc.sql("DELETE FROM email_verification_token WHERE user_id = ?").param(userId.value()).update();
    }
}
