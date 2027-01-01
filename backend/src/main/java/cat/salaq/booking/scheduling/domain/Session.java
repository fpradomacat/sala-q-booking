package cat.salaq.booking.scheduling.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * One concrete occurrence of an {@link Activity}.
 *
 * <p>The constructor only checks structural invariants, so past sessions can
 * still be loaded from storage. Rules about <em>creating</em> a session live in
 * the {@code schedule} factories.
 *
 * <p>{@code instructorId} references a user owned by the identity module; it is
 * deliberately a plain id, not an object, to keep the modules decoupled.
 */
public record Session(
        SessionId id,
        ActivityId activityId,
        RoomId roomId,
        UUID instructorId,
        Instant startsAt,
        Duration duration,
        int capacity,
        SessionStatus status,
        String instructions,
        UUID seriesId) {

    private static final int MAX_INSTRUCTIONS_LENGTH = 2000;

    /** A session without special indications. */
    public Session(
            SessionId id,
            ActivityId activityId,
            RoomId roomId,
            UUID instructorId,
            Instant startsAt,
            Duration duration,
            int capacity,
            SessionStatus status) {
        this(id, activityId, roomId, instructorId, startsAt, duration, capacity, status, null, null);
    }

    /** A session that does not belong to a series. */
    public Session(
            SessionId id,
            ActivityId activityId,
            RoomId roomId,
            UUID instructorId,
            Instant startsAt,
            Duration duration,
            int capacity,
            SessionStatus status,
            String instructions) {
        this(id, activityId, roomId, instructorId, startsAt, duration, capacity, status, instructions, null);
    }

    public Session {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(activityId, "activityId");
        Objects.requireNonNull(roomId, "roomId");
        Objects.requireNonNull(instructorId, "instructorId");
        Objects.requireNonNull(startsAt, "startsAt");
        Objects.requireNonNull(duration, "duration");
        Objects.requireNonNull(status, "status");
        if (duration.isNegative() || duration.isZero()) {
            throw new RuleViolationException("Session duration must be positive");
        }
        if (capacity <= 0) {
            throw new RuleViolationException("Session capacity must be positive");
        }
        if (instructions != null) {
            instructions = instructions.strip();
            if (instructions.isEmpty()) {
                instructions = null;
            } else if (instructions.length() > MAX_INSTRUCTIONS_LENGTH) {
                throw new RuleViolationException("The indications are too long");
            }
        }
    }

    /** Schedules a session using the activity's default capacity. */
    public static Session schedule(
            Activity activity, Room room, UUID instructorId, Instant startsAt, Instant now) {
        return schedule(activity, room, instructorId, startsAt, activity.defaultCapacity(), now);
    }

    /** Schedules a session with an explicit capacity (R1, R11). */
    public static Session schedule(
            Activity activity,
            Room room,
            UUID instructorId,
            Instant startsAt,
            int capacity,
            Instant now) {
        return schedule(activity, room, instructorId, startsAt, capacity, null, now);
    }

    /** Schedules a session with an explicit capacity and special indications for the people who book. */
    public static Session schedule(
            Activity activity,
            Room room,
            UUID instructorId,
            Instant startsAt,
            int capacity,
            String instructions,
            Instant now) {
        return schedule(activity, room, instructorId, startsAt, capacity, instructions, null, now);
    }

    /** Schedules one session of a series; {@code seriesId} ties together the sessions created together. */
    public static Session schedule(
            Activity activity,
            Room room,
            UUID instructorId,
            Instant startsAt,
            int capacity,
            String instructions,
            UUID seriesId,
            Instant now) {
        Objects.requireNonNull(activity, "activity");
        Objects.requireNonNull(room, "room");
        Objects.requireNonNull(startsAt, "startsAt");
        Objects.requireNonNull(now, "now");
        if (!startsAt.isAfter(now)) {
            throw new RuleViolationException("A session must start in the future");
        }
        if (capacity > room.maxCapacity()) {
            throw new RuleViolationException(
                    "Capacity %d exceeds the room maximum of %d"
                            .formatted(capacity, room.maxCapacity()));
        }
        return new Session(
                SessionId.newId(),
                activity.id(),
                room.id(),
                instructorId,
                startsAt,
                activity.duration(),
                capacity,
                SessionStatus.SCHEDULED,
                instructions,
                seriesId);
    }

    /**
     * Cancels the session. Only sessions that have not started can be cancelled, and
     * only once.
     */
    public Session cancel(Instant now) {
        if (status == SessionStatus.CANCELLED) {
            throw new RuleViolationException("The session is already cancelled");
        }
        if (!startsAt.isAfter(now)) {
            throw new RuleViolationException("A session that has already started cannot be cancelled");
        }
        return new Session(id, activityId, roomId, instructorId, startsAt, duration, capacity, SessionStatus.CANCELLED, instructions, seriesId);
    }

    /**
     * The same session with another capacity (R11). Never above what the room holds, and
     * only while the session is still ahead.
     */
    public Session withCapacity(int newCapacity, Room room, Instant now) {
        if (status == SessionStatus.CANCELLED) {
            throw new RuleViolationException("The session is cancelled");
        }
        if (!startsAt.isAfter(now)) {
            throw new RuleViolationException("A session that has already started cannot be changed");
        }
        if (newCapacity < 1) {
            throw new RuleViolationException("Capacity must be at least 1");
        }
        if (newCapacity > room.maxCapacity()) {
            throw new RuleViolationException(
                    "Capacity %d exceeds the room maximum of %d".formatted(newCapacity, room.maxCapacity()));
        }
        return new Session(id, activityId, roomId, instructorId, startsAt, duration, newCapacity, status, instructions, seriesId);
    }

    /** The same session with other special indications (or none, with {@code null}). */
    public Session withInstructions(String newInstructions, Instant now) {
        if (status == SessionStatus.CANCELLED) {
            throw new RuleViolationException("The session is cancelled");
        }
        if (!startsAt.isAfter(now)) {
            throw new RuleViolationException("A session that has already started cannot be changed");
        }
        return new Session(id, activityId, roomId, instructorId, startsAt, duration, capacity, status, newInstructions, seriesId);
    }

    public Instant endsAt() {
        return startsAt.plus(duration);
    }
}
