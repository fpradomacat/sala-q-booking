package cat.salaq.booking.scheduling.domain;

import java.time.Duration;
import java.util.Objects;

/** A kind of class ("Vinyasa Yoga"). A template: it has no date. */
public record Activity(
        ActivityId id, String name, String description, int defaultCapacity, Duration duration) {

    public Activity {
        Objects.requireNonNull(id, "id");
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
