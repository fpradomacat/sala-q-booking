package cat.salaq.booking.scheduling.infrastructure.persistence;

import cat.salaq.booking.scheduling.application.ActivityPhotos;
import cat.salaq.booking.scheduling.domain.ActivityId;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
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
    public void save(ActivityId activityId, UUID ownerId, byte[] bytes, String contentType, Instant now) {
        jdbc.sql(
                        """
                        INSERT INTO activity_photo (activity_id, owner_id, content_type, bytes, updated_at) VALUES (?, ?, ?, ?, ?)
                        ON CONFLICT (activity_id, owner_id) DO UPDATE
                        SET content_type = EXCLUDED.content_type, bytes = EXCLUDED.bytes, updated_at = EXCLUDED.updated_at
                        """)
                .params(activityId.value(), ownerId, contentType, bytes, Timestamp.from(now))
                .update();
    }

    @Override
    public Optional<Stored> find(ActivityId activityId, UUID ownerId) {
        return jdbc.sql("SELECT bytes, content_type, updated_at FROM activity_photo WHERE activity_id = ? AND owner_id = ?")
                .params(activityId.value(), ownerId)
                .query((rs, row) -> new Stored(rs.getBytes("bytes"), rs.getString("content_type"), rs.getTimestamp("updated_at").getTime()))
                .optional();
    }

    @Override
    public void delete(ActivityId activityId, UUID ownerId) {
        jdbc.sql("DELETE FROM activity_photo WHERE activity_id = ? AND owner_id = ?").params(activityId.value(), ownerId).update();
    }

    @Override
    public List<Entry> entriesOf(Collection<ActivityId> activityIds) {
        if (activityIds.isEmpty()) {
            return List.of();
        }
        return jdbc.sql("SELECT activity_id, owner_id, updated_at FROM activity_photo WHERE activity_id IN (:ids)")
                .param("ids", activityIds.stream().map(ActivityId::value).toList())
                .query(JdbcActivityPhotos::entry)
                .list();
    }

    @Override
    public List<Entry> entriesOwnedBy(UUID ownerId) {
        return jdbc.sql("SELECT activity_id, owner_id, updated_at FROM activity_photo WHERE owner_id = ?")
                .param(ownerId)
                .query(JdbcActivityPhotos::entry)
                .list();
    }

    private static Entry entry(java.sql.ResultSet rs, int row) throws java.sql.SQLException {
        return new Entry(
                new ActivityId(rs.getObject("activity_id", UUID.class)),
                rs.getObject("owner_id", UUID.class),
                rs.getTimestamp("updated_at").getTime());
    }
}
