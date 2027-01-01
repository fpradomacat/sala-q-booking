package cat.salaq.booking.scheduling.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SessionTest {

    private static final Instant NOW = Instant.parse("2027-01-10T10:00:00Z");
    private static final Instant TOMORROW = NOW.plus(Duration.ofDays(1));
    private static final UUID INSTRUCTOR = UUID.randomUUID();

    private final Room room = new Room(new RoomId(UUID.randomUUID()), "Sala Q", 8);
    private final Activity yoga =
            new Activity(ActivityId.newId(), java.util.UUID.randomUUID(), "Vinyasa Yoga", "", 6, Duration.ofMinutes(75));

    @Test
    void usesTheActivityDefaultsWhenNoCapacityIsGiven() {
        var session = Session.schedule(yoga, room, INSTRUCTOR, TOMORROW, NOW);

        assertThat(session.capacity()).isEqualTo(6);
        assertThat(session.duration()).isEqualTo(Duration.ofMinutes(75));
        assertThat(session.status()).isEqualTo(SessionStatus.SCHEDULED);
        assertThat(session.activityId()).isEqualTo(yoga.id());
        assertThat(session.roomId()).isEqualTo(room.id());
    }

    @Test
    void computesWhenItEnds() {
        var session = Session.schedule(yoga, room, INSTRUCTOR, TOMORROW, NOW);

        assertThat(session.endsAt()).isEqualTo(TOMORROW.plus(Duration.ofMinutes(75)));
    }

    @Test
    void allowsAnExplicitCapacityUpToTheRoomMaximum() {
        var session = Session.schedule(yoga, room, INSTRUCTOR, TOMORROW, 8, NOW);

        assertThat(session.capacity()).isEqualTo(8);
    }

    @Test
    void rejectsACapacityAboveTheRoomMaximum() {
        assertThatThrownBy(() -> Session.schedule(yoga, room, INSTRUCTOR, TOMORROW, 9, NOW))
                .isInstanceOf(RuleViolationException.class)
                .hasMessageContaining("exceeds the room maximum of 8");
    }

    @Test
    void rejectsADefaultCapacityThatDoesNotFitTheRoom() {
        var bigClass = new Activity(ActivityId.newId(), java.util.UUID.randomUUID(), "Big class", "", 12, Duration.ofHours(1));

        assertThatThrownBy(() -> Session.schedule(bigClass, room, INSTRUCTOR, TOMORROW, NOW))
                .isInstanceOf(RuleViolationException.class);
    }

    @Test
    void rejectsASessionThatStartsInThePast() {
        assertThatThrownBy(
                        () ->
                                Session.schedule(
                                        yoga, room, INSTRUCTOR, NOW.minusSeconds(1), NOW))
                .isInstanceOf(RuleViolationException.class)
                .hasMessageContaining("future");
    }

    @Test
    void rejectsASessionThatStartsRightNow() {
        assertThatThrownBy(() -> Session.schedule(yoga, room, INSTRUCTOR, NOW, NOW))
                .isInstanceOf(RuleViolationException.class);
    }

    @Test
    void rejectsANonPositiveCapacity() {
        assertThatThrownBy(() -> Session.schedule(yoga, room, INSTRUCTOR, TOMORROW, 0, NOW))
                .isInstanceOf(RuleViolationException.class);
    }

    @Test
    void canBeRehydratedEvenWhenItAlreadyHappened() {
        var past =
                new Session(
                        SessionId.newId(),
                        yoga.id(),
                        room.id(),
                        INSTRUCTOR,
                        NOW.minus(Duration.ofDays(30)),
                        Duration.ofHours(1),
                        5,
                        SessionStatus.SCHEDULED);

        assertThat(past.startsAt()).isBefore(NOW);
    }

    @Test
    void cancellingKeepsEverythingButTheStatus() {
        var session = Session.schedule(yoga, room, INSTRUCTOR, TOMORROW, NOW);

        var cancelled = session.cancel(NOW);

        assertThat(cancelled.status()).isEqualTo(SessionStatus.CANCELLED);
        assertThat(cancelled).usingRecursiveComparison().ignoringFields("status").isEqualTo(session);
        assertThat(session.status()).isEqualTo(SessionStatus.SCHEDULED); // immutable
    }

    @Test
    void cannotCancelTwice() {
        var cancelled = Session.schedule(yoga, room, INSTRUCTOR, TOMORROW, NOW).cancel(NOW);

        assertThatThrownBy(() -> cancelled.cancel(NOW)).isInstanceOf(RuleViolationException.class);
    }

    @Test
    void cannotCancelOnceItHasStarted() {
        var session = Session.schedule(yoga, room, INSTRUCTOR, TOMORROW, NOW);

        assertThatThrownBy(() -> session.cancel(TOMORROW)).isInstanceOf(RuleViolationException.class);
    }

    @Test
    void capacityCanChangeUpToTheRoomMaximumWhileTheSessionIsAhead() {
        var session = Session.schedule(yoga, room, INSTRUCTOR, TOMORROW, NOW);

        assertThat(session.withCapacity(8, room, NOW).capacity()).isEqualTo(8);
        assertThat(session.withCapacity(1, room, NOW).capacity()).isEqualTo(1);
        assertThatThrownBy(() -> session.withCapacity(9, room, NOW)).isInstanceOf(RuleViolationException.class);
        assertThatThrownBy(() -> session.withCapacity(0, room, NOW)).isInstanceOf(RuleViolationException.class);
    }

    @Test
    void capacityCannotChangeOnceTheSessionStartedOrWasCancelled() {
        var session = Session.schedule(yoga, room, INSTRUCTOR, TOMORROW, NOW);

        assertThatThrownBy(() -> session.withCapacity(4, room, TOMORROW)).isInstanceOf(RuleViolationException.class);
        assertThatThrownBy(() -> session.cancel(NOW).withCapacity(4, room, NOW)).isInstanceOf(RuleViolationException.class);
    }
}
