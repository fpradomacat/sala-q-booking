package cat.salaq.booking.scheduling.application;

import java.time.Instant;
import java.util.List;

/**
 * The requested sessions would put two things in the same room or the same instructor in two
 * places at once. Nothing is created. An empty list means another request won the race and the
 * details are not known.
 */
public class SchedulingConflictException extends RuntimeException {

    public enum Cause {
        ROOM,
        INSTRUCTOR
    }

    /** A requested session that clashes with one that already exists. */
    public record Conflict(Instant startsAt, Cause cause) {}

    private final transient List<Conflict> conflicts;

    public SchedulingConflictException(List<Conflict> conflicts) {
        super("The room or the instructor is already taken at that time");
        this.conflicts = List.copyOf(conflicts);
    }

    public List<Conflict> conflicts() {
        return conflicts;
    }
}
