package cat.salaq.booking.scheduling.domain;

import java.time.Duration;
import java.util.Objects;
import java.util.UUID;

/**
 * A class an instructor teaches ("Vinyasa Yoga"): their own name, description, usual duration and
 * capacity. A template without a date; the instructor schedules sessions of it.
 */
public record Activity(
        ActivityId id, UUID ownerId, String name, String description, int defaultCapacity, Duration duration) {

    /** The same activity, for sessions of another length. */
    public Activity withDuration(Duration other) {
        return new Activity(id, ownerId, name, description, defaultCapacity, other);
    }

    public Activity {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(ownerId, "ownerId");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(description, "description");
        Objects.requireNonNull(duration, "duration");
        if (name.isBlank()) {
            throw new RuleViolationException("An activity needs a name");
        }
        if (defaultCapacity <= 0) {
            throw new RuleViolationException("Default capacity must be positive");
        }
        if (duration.isNegative() || duration.isZero()) {
            throw new RuleViolationException("Activity duration must be positive");
        }
    }
}
