package cat.salaq.booking.scheduling.domain;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RoomAndActivityTest {

    @Test
    void aRoomNeedsAPositiveCapacity() {
        assertThatThrownBy(() -> new Room(new RoomId(UUID.randomUUID()), "Sala Q", 0))
                .isInstanceOf(RuleViolationException.class);
    }

    @Test
    void aRoomNeedsAName() {
        assertThatThrownBy(() -> new Room(new RoomId(UUID.randomUUID()), " ", 8))
                .isInstanceOf(RuleViolationException.class);
    }

    @Test
    void anActivityNeedsAPositiveDefaultCapacity() {
        assertThatThrownBy(
                        () -> new Activity(ActivityId.newId(), java.util.UUID.randomUUID(), "Yoga", "", 0, Duration.ofHours(1)))
                .isInstanceOf(RuleViolationException.class);
    }

    @Test
    void anActivityNeedsAPositiveDuration() {
        assertThatThrownBy(() -> new Activity(ActivityId.newId(), java.util.UUID.randomUUID(), "Yoga", "", 6, Duration.ZERO))
                .isInstanceOf(RuleViolationException.class);
    }

    @Test
    void anActivityNeedsAName() {
        assertThatThrownBy(
                        () -> new Activity(ActivityId.newId(), java.util.UUID.randomUUID(), "", "", 6, Duration.ofHours(1)))
                .isInstanceOf(RuleViolationException.class);
    }
}
