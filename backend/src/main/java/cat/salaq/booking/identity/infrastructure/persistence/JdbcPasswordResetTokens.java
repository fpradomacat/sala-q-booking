package cat.salaq.booking.identity.infrastructure.persistence;

import cat.salaq.booking.identity.application.PasswordResetTokens;
import cat.salaq.booking.identity.domain.UserId;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Adapter: password reset tokens in a plain table. */
@Repository
class JdbcPasswordResetTokens implements PasswordResetTokens {

    private final JdbcClient jdbc;

    JdbcPasswordResetTokens(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void save(String tokenHash, UserId userId, Instant createdAt, Instant expiresAt) {
        jdbc.sql("INSERT INTO password_reset_token (token_hash, user_id, created_at, expires_at) VALUES (?, ?, ?, ?)")
                .params(tokenHash, userId.value(), Timestamp.from(createdAt), Timestamp.from(expiresAt))
                .update();
    }

    @Override
    public Optional<Stored> find(String tokenHash) {
        return jdbc.sql("SELECT user_id, expires_at FROM password_reset_token WHERE token_hash = ?")
                .param(tokenHash)
                .query((rs, row) -> new Stored(
                        new UserId(rs.getObject("user_id", UUID.class)), rs.getTimestamp("expires_at").toInstant()))
                .optional();
    }

    @Override
    public void deleteAllFor(UserId userId) {
        jdbc.sql("DELETE FROM password_reset_token WHERE user_id = ?").param(userId.value()).update();
    }
}
