package cat.salaq.booking.scheduling.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cat.salaq.booking.scheduling.SessionCancelled;
import cat.salaq.booking.scheduling.domain.Activity;
import cat.salaq.booking.scheduling.domain.ActivityId;
import cat.salaq.booking.scheduling.domain.Room;
import cat.salaq.booking.scheduling.domain.RoomId;
import cat.salaq.booking.scheduling.domain.RuleViolationException;
import cat.salaq.booking.scheduling.domain.Session;
import cat.salaq.booking.scheduling.domain.SessionId;
import cat.salaq.booking.scheduling.domain.SessionStatus;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AdminCatalogServicesTest {

    private static final Instant NOW = Instant.parse("2027-01-10T10:00:00Z");

    private final InMemoryRepositories.Sessions sessions = new InMemoryRepositories.Sessions();
    private final InMemoryRepositories.Activities activities = new InMemoryRepositories.Activities();
    private final InMemoryRepositories.Rooms rooms = new InMemoryRepositories.Rooms();
    private final List<Object> events = new ArrayList<>();
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    private final Room room = new Room(new RoomId(UUID.randomUUID()), "Sala Q", 8);

    @BeforeEach
    void setUp() {
        rooms.stored.put(room.id(), room);
    }

    // --- create activity ---------------------------------------------------------

    @Test
    void createsAnActivityWithItsDefaults() {
        var id = new CreateActivityService(activities, rooms).create(new CreateActivityCommand("Yoga", null, 6, 75));

        var saved = activities.stored.get(id);
        assertThat(saved.name()).isEqualTo("Yoga");
        assertThat(saved.description()).isEmpty();
        assertThat(saved.duration()).isEqualTo(Duration.ofMinutes(75));
    }

    @Test
    void rejectsADefaultCapacityLargerThanAnyRoom() {
        var service = new CreateActivityService(activities, rooms);

        assertThatThrownBy(() -> service.create(new CreateActivityCommand("Big", "", 9, 60)))
                .isInstanceOf(RuleViolationException.class)
                .hasMessageContaining("largest room");
        assertThat(activities.stored).isEmpty();
    }

    @Test
    void listsTheCatalogOrderedByName() {
        activities.save(new Activity(ActivityId.newId(), "Yoga", "", 6, Duration.ofHours(1)));
        activities.save(new Activity(ActivityId.newId(), "Breathwork", "", 8, Duration.ofHours(1)));
        var catalog = new ListCatalogService(activities, rooms);

        assertThat(catalog.activities()).extracting(Activity::name).containsExactly("Breathwork", "Yoga");
        assertThat(catalog.rooms()).containsExactly(room);
    }

    // --- cancel session ----------------------------------------------------------

    private Session sessionStarting(Instant startsAt, SessionStatus status) {
        var session =
                new Session(
                        SessionId.newId(), ActivityId.newId(), room.id(), UUID.randomUUID(),
                        startsAt, Duration.ofHours(1), 6, status);
        sessions.save(session);
        return session;
    }

    @Test
    void cancellingMarksTheSessionAndPublishesAnEvent() {
        var session = sessionStarting(NOW.plus(Duration.ofDays(1)), SessionStatus.SCHEDULED);

        new CancelSessionService(sessions, events::add, clock).cancel(session.id());

        assertThat(sessions.stored.get(session.id()).status()).isEqualTo(SessionStatus.CANCELLED);
        assertThat(events).containsExactly(new SessionCancelled(session.id().value()));
    }

    @Test
    void cancellingTwiceIsRejected() {
        var session = sessionStarting(NOW.plus(Duration.ofDays(1)), SessionStatus.CANCELLED);
        var service = new CancelSessionService(sessions, events::add, clock);

        assertThatThrownBy(() -> service.cancel(session.id())).isInstanceOf(RuleViolationException.class);
        assertThat(events).isEmpty();
    }

    @Test
    void aSessionThatAlreadyStartedCannotBeCancelled() {
        var session = sessionStarting(NOW.minusSeconds(60), SessionStatus.SCHEDULED);
        var service = new CancelSessionService(sessions, events::add, clock);

        assertThatThrownBy(() -> service.cancel(session.id()))
                .isInstanceOf(RuleViolationException.class)
                .hasMessageContaining("already started");
        assertThat(sessions.stored.get(session.id()).status()).isEqualTo(SessionStatus.SCHEDULED);
    }

    @Test
    void cancellingAnUnknownSessionFails() {
        var service = new CancelSessionService(sessions, events::add, clock);

        assertThatThrownBy(() -> service.cancel(SessionId.newId())).isInstanceOf(NotFoundException.class);
    }
}
