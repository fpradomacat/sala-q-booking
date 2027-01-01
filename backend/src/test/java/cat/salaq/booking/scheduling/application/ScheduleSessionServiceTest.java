package cat.salaq.booking.scheduling.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cat.salaq.booking.identity.UserDirectory;
import cat.salaq.booking.identity.UserSummary;
import cat.salaq.booking.scheduling.SessionScheduled;
import cat.salaq.booking.scheduling.domain.Activity;
import cat.salaq.booking.scheduling.domain.ActivityId;
import cat.salaq.booking.scheduling.domain.Room;
import cat.salaq.booking.scheduling.domain.RoomId;
import cat.salaq.booking.scheduling.domain.RuleViolationException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ScheduleSessionServiceTest {

    private static final Instant NOW = Instant.parse("2027-01-10T10:00:00Z");
    private static final Instant TOMORROW = NOW.plus(Duration.ofDays(1));
    private static final UUID INSTRUCTOR = UUID.randomUUID();

    private final InMemoryRepositories.Sessions sessions = new InMemoryRepositories.Sessions();
    private final InMemoryRepositories.Activities activities = new InMemoryRepositories.Activities();
    private final InMemoryRepositories.Rooms rooms = new InMemoryRepositories.Rooms();
    private final List<Object> publishedEvents = new ArrayList<>();

    private final Room room = new Room(new RoomId(UUID.randomUUID()), "Sala Q", 8);
    private final Activity yoga =
            new Activity(ActivityId.newId(), "Vinyasa Yoga", "", 6, Duration.ofMinutes(75));

    private final Set<UUID> instructors = new HashSet<>(Set.of(INSTRUCTOR));

    private ScheduleSessionService service;

    @BeforeEach
    void setUp() {
        activities.save(yoga);
        rooms.stored.put(room.id(), room);
        service =
                new ScheduleSessionService(
                        sessions,
                        activities,
                        rooms,
                        publishedEvents::add,
                        new UserDirectory() {
                            @Override
                            public boolean isEmailVerified(UUID userId) {
                                return true;
                            }

                            @Override
                            public boolean canLeadSessions(UUID userId) {
                                return instructors.contains(userId);
                            }

                            @Override
                            public java.util.List<UserSummary> summaries(java.util.Collection<UUID> userIds) {
                                return java.util.List.of();
                            }
                        },
                        Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void schedulesASessionAndStoresIt() {
        var id =
                service.schedule(
                        new ScheduleSessionCommand(yoga.id(), room.id(), INSTRUCTOR, TOMORROW, null));

        assertThat(sessions.stored).containsKey(id);
        assertThat(sessions.stored.get(id).capacity()).isEqualTo(6);
    }

    @Test
    void honoursAnExplicitCapacity() {
        var id =
                service.schedule(
                        new ScheduleSessionCommand(yoga.id(), room.id(), INSTRUCTOR, TOMORROW, 4));

        assertThat(sessions.stored.get(id).capacity()).isEqualTo(4);
    }

    @Test
    void publishesASessionScheduledEvent() {
        var id =
                service.schedule(
                        new ScheduleSessionCommand(yoga.id(), room.id(), INSTRUCTOR, TOMORROW, null));

        assertThat(publishedEvents)
                .containsExactly(new SessionScheduled(id.value(), INSTRUCTOR, TOMORROW, 6, 8));
    }

    @Test
    void rejectsAnInstructorWhoDoesNotExistOrCannotLeadSessions() {
        var command =
                new ScheduleSessionCommand(yoga.id(), room.id(), UUID.randomUUID(), TOMORROW, null);

        assertThatThrownBy(() -> service.schedule(command))
                .isInstanceOf(RuleViolationException.class)
                .hasMessageContaining("instructor");
        assertThat(sessions.stored).isEmpty();
    }

    @Test
    void failsWhenTheActivityDoesNotExist() {
        var command =
                new ScheduleSessionCommand(
                        ActivityId.newId(), room.id(), INSTRUCTOR, TOMORROW, null);

        assertThatThrownBy(() -> service.schedule(command)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void failsWhenTheRoomDoesNotExist() {
        var command =
                new ScheduleSessionCommand(
                        yoga.id(), new RoomId(UUID.randomUUID()), INSTRUCTOR, TOMORROW, null);

        assertThatThrownBy(() -> service.schedule(command)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void storesNothingAndPublishesNothingWhenARuleIsBroken() {
        var command =
                new ScheduleSessionCommand(yoga.id(), room.id(), INSTRUCTOR, TOMORROW, 99);

        assertThatThrownBy(() -> service.schedule(command))
                .isInstanceOf(RuleViolationException.class);
        assertThat(sessions.stored).isEmpty();
        assertThat(publishedEvents).isEmpty();
    }
}
