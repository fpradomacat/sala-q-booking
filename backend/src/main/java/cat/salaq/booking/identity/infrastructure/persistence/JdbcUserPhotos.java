package cat.salaq.booking.identity.infrastructure.persistence;

import cat.salaq.booking.identity.application.UserPhotos;
import cat.salaq.booking.identity.domain.UserId;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Adapter: profile photos in their own table. */
@Repository
class JdbcUserPhotos implements UserPhotos {

    private final JdbcClient jdbc;

    JdbcUserPhotos(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void save(UserId userId, byte[] bytes, String contentType, Instant now) {
        jdbc.sql(
                        """
                        INSERT INTO user_photo (user_id, content_type, bytes, updated_at) VALUES (?, ?, ?, ?)
                        ON CONFLICT (user_id) DO UPDATE
                        SET content_type = EXCLUDED.content_type, bytes = EXCLUDED.bytes, updated_at = EXCLUDED.updated_at
                        """)
                .params(userId.value(), contentType, bytes, Timestamp.from(now))
                .update();
    }

    @Override
    public Optional<Stored> find(UserId userId) {
        return jdbc.sql("SELECT bytes, content_type, updated_at FROM user_photo WHERE user_id = ?")
                .param(userId.value())
                .query((rs, row) -> new Stored(rs.getBytes("bytes"), rs.getString("content_type"), rs.getTimestamp("updated_at").getTime()))
                .optional();
    }

    @Override
    public void delete(UserId userId) {
        jdbc.sql("DELETE FROM user_photo WHERE user_id = ?").param(userId.value()).update();
    }

    @Override
    public Map<UUID, Long> versions(Collection<UUID> userIds) {
        var result = new HashMap<UUID, Long>();
        if (userIds.isEmpty()) {
            return result;
        }
        jdbc.sql("SELECT user_id, updated_at FROM user_photo WHERE user_id IN (:ids)")
                .param("ids", userIds)
                .query((rs, row) -> {
                    result.put(rs.getObject("user_id", UUID.class), rs.getTimestamp("updated_at").getTime());
                    return null;
                })
                .list();
        return result;
    }
}
