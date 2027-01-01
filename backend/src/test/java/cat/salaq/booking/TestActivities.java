package cat.salaq.booking;

import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Activities belong to instructors and only they create them through the API. Tests that need one
 * as a fixture (not as the thing under test) insert it here.
 */
final class TestActivities {

    private TestActivities() {}

    /** Inserts an activity owned by {@code ownerId} and returns its id. */
    static String insert(JdbcTemplate jdbc, Object ownerId, String name, int capacity) {
        var id = UUID.randomUUID();
        jdbc.update(
                "insert into activity (id, owner_id, name, description, default_capacity, duration_minutes) values (?, ?, ?, 'd', ?, 60)",
                id, UUID.fromString(ownerId.toString()), name, capacity);
        return id.toString();
    }
}
