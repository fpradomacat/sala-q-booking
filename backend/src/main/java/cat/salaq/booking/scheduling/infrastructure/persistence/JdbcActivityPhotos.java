package cat.salaq.booking.scheduling.infrastructure.persistence;

import cat.salaq.booking.scheduling.application.ActivityPhotos;
import cat.salaq.booking.scheduling.domain.ActivityId;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Adapter: activity pictures in their own table. */
@Repository
class JdbcActivityPhotos implements ActivityPhotos {

    private final JdbcClient jdbc;

    JdbcActivityPhotos(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void save(ActivityId activityId, byte[] bytes, String contentType, Instant now) {
        jdbc.sql(
                        """
                        INSERT INTO activity_photo (activity_id, content_type, bytes, updated_at) VALUES (?, ?, ?, ?)
                        ON CONFLICT (activity_id) DO UPDATE
                        SET content_type = EXCLUDED.content_type, bytes = EXCLUDED.bytes, updated_at = EXCLUDED.updated_at
                        """)
                .params(activityId.value(), contentType, bytes, Timestamp.from(now))
                .update();
    }

    @Override
    public Optional<Stored> find(ActivityId activityId) {
        return jdbc.sql("SELECT bytes, content_type, updated_at FROM activity_photo WHERE activity_id = ?")
                .param(activityId.value())
                .query((rs, row) -> new Stored(rs.getBytes("bytes"), rs.getString("content_type"), rs.getTimestamp("updated_at").getTime()))
                .optional();
    }

    @Override
    public void delete(ActivityId activityId) {
        jdbc.sql("DELETE FROM activity_photo WHERE activity_id = ?").param(activityId.value()).update();
    }

    @Override
    public Map<ActivityId, Long> versionsOf(Collection<ActivityId> activityIds) {
        var result = new HashMap<ActivityId, Long>();
        if (activityIds.isEmpty()) {
            return result;
        }
        jdbc.sql("SELECT activity_id, updated_at FROM activity_photo WHERE activity_id IN (:ids)")
                .param("ids", activityIds.stream().map(ActivityId::value).toList())
                .query((rs, row) -> {
                    result.put(new ActivityId(rs.getObject("activity_id", UUID.class)), rs.getTimestamp("updated_at").getTime());
                    return null;
                })
                .list();
        return result;
    }
}
