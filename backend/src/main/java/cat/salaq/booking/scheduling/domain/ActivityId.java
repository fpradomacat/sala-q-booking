package cat.salaq.booking.scheduling.domain;

import java.util.Objects;
import java.util.UUID;

public record ActivityId(UUID value) {

    public ActivityId {
        Objects.requireNonNull(value, "value");
    }

    public static ActivityId newId() {
        return new ActivityId(UUID.randomUUID());
    }
}
