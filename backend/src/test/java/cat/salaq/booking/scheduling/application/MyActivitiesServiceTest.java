package cat.salaq.booking.scheduling.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cat.salaq.booking.scheduling.domain.ActivityId;
import cat.salaq.booking.scheduling.domain.Room;
import cat.salaq.booking.scheduling.domain.RoomId;
import cat.salaq.booking.scheduling.domain.RuleViolationException;
import cat.salaq.booking.scheduling.domain.Session;
import cat.salaq.booking.scheduling.domain.SessionId;
import cat.salaq.booking.scheduling.domain.SessionStatus;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class MyActivitiesServiceTest {

    private final InMemoryRepositories.Activities activities = new InMemoryRepositories.Activities();
    private final InMemoryRepositories.Rooms rooms = new InMemoryRepositories.Rooms();
    private final InMemoryRepositories.Sessions sessions = new InMemoryRepositories.Sessions();
    private final MyActivitiesService service = new MyActivitiesService(activities, rooms, sessions);

    private final Requester ana = new Requester(UUID.randomUUID(), false, true);
    private final Requester bea = new Requester(UUID.randomUUID(), false, true);
    private final Room room = new Room(new RoomId(UUID.randomUUID()), "Sala Q", 8);

    @BeforeEach
    void setUp() {
        rooms.stored.put(room.id(), room);
    }

    private ActivityId create(Requester who, String name) {
        return service.create(who, new CreateActivityCommand(name, "", 6, 75));
    }

    @Test
    void anActivityBelongsToTheInstructorWhoCreatedItAndDefaultsTheDescription() {
        var id = service.create(ana, new CreateActivityCommand("Yoga", null, 6, 75));

        var saved = activities.stored.get(id);
        assertThat(saved.ownerId()).isEqualTo(ana.userId());
        assertThat(saved.description()).isEmpty();
        assertThat(saved.duration()).isEqualTo(Duration.ofMinutes(75));
    }

    @Test
    void twoInstructorsCanBothTeachYogaAndEachSeesOnlyTheirOwn() {
        create(ana, "Yoga");
        create(bea, "Yoga");
        create(bea, "Breathwork");

        assertThat(service.of(ana)).hasSize(1);
        assertThat(service.of(bea)).extracting(a -> a.name()).containsExactly("Breathwork", "Yoga");
    }

    @Test
    void onlyInstructorsHaveActivities() {
        var admin = new Requester(UUID.randomUUID(), true, false);
        var client = new Requester(UUID.randomUUID(), false, false);

        assertThatThrownBy(() -> create(admin, "Yoga")).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.of(client)).isInstanceOf(ForbiddenException.class);
    }

    @Test
    void theOwnerUpdatesKeepingTheId_butNobodyElseDoes() {
        var id = create(ana, "Yoga");

        service.update(ana, id, new CreateActivityCommand("Vinyasa", "Flow", 5, 60));

        assertThat(activities.stored.get(id).name()).isEqualTo("Vinyasa");
        assertThat(activities.stored.get(id).ownerId()).isEqualTo(ana.userId());
        assertThatThrownBy(() -> service.update(bea, id, new CreateActivityCommand("Mine", "", 5, 60)))
                .isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.delete(bea, id)).isInstanceOf(ForbiddenException.class);
        assertThat(activities.stored).containsKey(id);
    }

    @Test
    void anUnknownActivityOrOneBeyondTheRoomFails() {
        var id = create(ana, "Yoga");

        assertThatThrownBy(() -> service.update(ana, ActivityId.newId(), new CreateActivityCommand("X", "", 4, 60)))
                .isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.update(ana, id, new CreateActivityCommand("X", "", 9, 60)))
                .isInstanceOf(RuleViolationException.class)
                .hasMessageContaining("largest room");
        assertThatThrownBy(() -> service.create(ana, new CreateActivityCommand("Big", "", 9, 60)))
                .isInstanceOf(RuleViolationException.class);
    }

    @Test
    void deletesAnActivityNobodyScheduled_butNotOneWithSessions() {
        var unused = create(ana, "Unused");
        var used = create(ana, "Used");
        sessions.save(new Session(SessionId.newId(), used, room.id(), ana.userId(),
                Instant.parse("2027-02-01T10:00:00Z"), Duration.ofMinutes(75), 6, SessionStatus.SCHEDULED));

        service.delete(ana, unused);

        assertThat(activities.stored).doesNotContainKey(unused);
        assertThatThrownBy(() -> service.delete(ana, used))
                .isInstanceOf(RuleViolationException.class)
                .hasMessageContaining("has sessions");
    }
}
