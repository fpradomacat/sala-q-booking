package cat.salaq.booking.scheduling.domain;

import java.util.Objects;

/** A physical room with a hard limit on how many people fit (R1). */
public record Room(RoomId id, String name, int maxCapacity) {

    public Room {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        if (name.isBlank()) {
            throw new RuleViolationException("A room needs a name");
        }
        if (maxCapacity <= 0) {
            throw new RuleViolationException("Room capacity must be positive");
        }
    }
}
