package cat.salaq.booking;

import cat.salaq.booking.IntegrationTest;
import static org.assertj.core.api.Assertions.assertThat;

import java.sql.DriverManager;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

/**
 * Databases that already hold overlapping sessions must still migrate: the later session is
 * cancelled together with its bookings, and the database then refuses new overlaps.
 */
@IntegrationTest
@Testcontainers
class OverlapMigrationTest {

    @Container static PostgreSQLContainer postgres = new PostgreSQLContainer(DockerImageName.parse("postgres:17"));

    private static final String ROOM = "00000000-0000-0000-0000-00000000a001"; // seeded by V2

    @Test
    void overlappingSessionsAreResolvedInsteadOfBlockingTheMigration() throws Exception {
        Flyway.configure().dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                .target("9").load().migrate();

        var activity = UUID.randomUUID();
        var coach = UUID.randomUUID();
        var first = UUID.randomUUID();
        var second = UUID.randomUUID();
        var separate = UUID.randomUUID();
        try (var db = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
                var st = db.createStatement()) {
            st.execute("INSERT INTO activity (id, name, default_capacity, duration_minutes) VALUES ('%s','A',6,60)".formatted(activity));
            st.execute(("INSERT INTO session (id, activity_id, room_id, instructor_id, starts_at, duration_minutes, capacity, status) VALUES "
                    + "('%s','%s','%s','%s','2027-06-01T18:00:00Z',60,6,'SCHEDULED'),"
                    + "('%s','%s','%s','%s','2027-06-01T18:30:00Z',60,6,'SCHEDULED'),"
                    + "('%s','%s','%s','%s','2027-06-02T18:00:00Z',60,6,'SCHEDULED')")
                            .formatted(first, activity, ROOM, coach, second, activity, ROOM, UUID.randomUUID(),
                                    separate, activity, ROOM, coach));
            st.execute(("INSERT INTO session_bookings (session_id, starts_at, capacity, cancelled, version, instructor_id, room_max_capacity) VALUES "
                    + "('%s','2027-06-01T18:30:00Z',6,false,0,'%s',8)").formatted(second, UUID.randomUUID()));
            st.execute(("INSERT INTO booking (id, session_id, client_id, status, position, requested_at) VALUES "
                    + "('%s','%s','%s','CONFIRMED',1,now())").formatted(UUID.randomUUID(), second, UUID.randomUUID()));

            Flyway.configure().dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                    .load().migrate();

            try (var rs = st.executeQuery("SELECT owner_id FROM activity WHERE id = '%s'".formatted(activity))) {
                assertThat(rs.next()).isTrue(); // V14: owned by the instructor of its earliest session
                assertThat(rs.getString(1)).isEqualTo(coach.toString());
            }
            assertThat(status(st, first)).isEqualTo("SCHEDULED"); // starts first: kept
            assertThat(status(st, second)).isEqualTo("CANCELLED");
            assertThat(status(st, separate)).isEqualTo("SCHEDULED"); // no overlap: untouched
            try (var rs = st.executeQuery("SELECT status FROM booking WHERE session_id = '%s'".formatted(second))) {
                assertThat(rs.next()).isTrue();
                assertThat(rs.getString(1)).isEqualTo("CANCELLED_BY_STUDIO");
            }
        }
    }

    private static String status(java.sql.Statement st, UUID id) throws Exception {
        try (var rs = st.executeQuery("SELECT status FROM session WHERE id = '%s'".formatted(id))) {
            rs.next();
            return rs.getString(1);
        }
    }
}
