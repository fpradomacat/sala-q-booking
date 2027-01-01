package cat.salaq.booking.identity.infrastructure.persistence;

import cat.salaq.booking.identity.application.RefreshTokens;
import cat.salaq.booking.identity.domain.UserId;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Adapter: refresh tokens in a plain table. */
@Repository
class JdbcRefreshTokens implements RefreshTokens {

    private final JdbcClient jdbc;

    JdbcRefreshTokens(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void save(String tokenHash, UserId userId, Instant createdAt, Instant expiresAt) {
        jdbc.sql("INSERT INTO refresh_token (token_hash, user_id, created_at, expires_at) VALUES (?, ?, ?, ?)")
                .params(tokenHash, userId.value(), Timestamp.from(createdAt), Timestamp.from(expiresAt))
                .update();
    }

    @Override
    public Optional<Stored> find(String tokenHash) {
        return jdbc.sql("SELECT user_id, expires_at, replaced_at FROM refresh_token WHERE token_hash = ?")
                .param(tokenHash)
                .query((rs, row) -> new Stored(
                        new UserId(rs.getObject("user_id", UUID.class)),
                        rs.getTimestamp("expires_at").toInstant(),
                        rs.getTimestamp("replaced_at") == null ? null : rs.getTimestamp("replaced_at").toInstant()))
                .optional();
    }

    @Override
    public boolean markReplaced(String tokenHash, Instant at) {
        return jdbc.sql("UPDATE refresh_token SET replaced_at = ? WHERE token_hash = ? AND replaced_at IS NULL")
                        .params(Timestamp.from(at), tokenHash)
                        .update()
                == 1;
    }

    @Override
    public void delete(String tokenHash) {
        jdbc.sql("DELETE FROM refresh_token WHERE token_hash = ?").param(tokenHash).update();
    }

    @Override
    public void deleteAllFor(UserId userId) {
        jdbc.sql("DELETE FROM refresh_token WHERE user_id = ?").param(userId.value()).update();
    }

    @Override
    public void deleteExpiredBefore(Instant instant) {
        jdbc.sql("DELETE FROM refresh_token WHERE expires_at < ?").param(Timestamp.from(instant)).update();
    }
}
