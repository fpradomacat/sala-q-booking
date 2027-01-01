package cat.salaq.booking.scheduling.infrastructure.persistence;

import cat.salaq.booking.scheduling.application.SeriesRegistry;
import cat.salaq.booking.scheduling.domain.Recurrence;
import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Adapter: series in a plain table. */
@Repository
class JdbcSeriesRegistry implements SeriesRegistry {

    private final JdbcClient jdbc;

    JdbcSeriesRegistry(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void register(Info series) {
        jdbc.sql("INSERT INTO session_series (id, kind, open_ended, first_starts_at) VALUES (?, ?, ?, ?)")
                .params(series.id(), series.kind().name(), series.openEnded(), Timestamp.from(series.firstStartsAt()))
                .update();
    }

    @Override
    public Optional<Info> find(UUID id) {
        return jdbc.sql("SELECT id, kind, open_ended, first_starts_at FROM session_series WHERE id = ?")
                .param(id)
                .query(JdbcSeriesRegistry::map)
                .optional();
    }

    @Override
    public List<Info> openEnded() {
        return jdbc.sql("SELECT id, kind, open_ended, first_starts_at FROM session_series WHERE open_ended")
                .query(JdbcSeriesRegistry::map)
                .list();
    }

    private static Info map(java.sql.ResultSet rs, int row) throws java.sql.SQLException {
        return new Info(
                rs.getObject("id", UUID.class),
                Recurrence.Kind.valueOf(rs.getString("kind")),
                rs.getBoolean("open_ended"),
                rs.getTimestamp("first_starts_at").toInstant());
    }
}
