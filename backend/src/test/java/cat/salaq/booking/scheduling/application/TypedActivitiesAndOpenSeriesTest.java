package cat.salaq.booking.scheduling.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cat.salaq.booking.identity.UserDirectory;
import cat.salaq.booking.identity.UserSummary;
import cat.salaq.booking.scheduling.SessionScheduled;
import cat.salaq.booking.scheduling.SessionsProposed;
import cat.salaq.booking.scheduling.domain.Recurrence;
import cat.salaq.booking.scheduling.domain.Room;
import cat.salaq.booking.scheduling.domain.RoomId;
import cat.salaq.booking.scheduling.domain.RuleViolationException;
import cat.salaq.booking.scheduling.domain.Session;
import cat.salaq.booking.scheduling.domain.SessionStatus;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** An activity is typed by its instructor, the only room is implied, and a series may never end. */
class TypedActivitiesAndOpenSeriesTest {

    private static final UUID ANA = UUID.randomUUID();
    private static final UUID BEA = UUID.randomUUID();
    private static final Instant START = Instant.parse("2027-01-11T17:30:00Z"); // Monday 18:30 in Madrid

    private final InMemoryRepositories.Sessions sessions = new InMemoryRepositories.Sessions();
    private final InMemoryRepositories.Activities activities = new InMemoryRepositories.Activities();
    private final InMemoryRepositories.Rooms rooms = new InMemoryRepositories.Rooms();
    private final InMemoryRepositories.Series series = new InMemoryRepositories.Series();
    private final List<Object> events = new ArrayList<>();
    private Clock clock = Clock.fixed(Instant.parse("2027-01-10T10:00:00Z"), ZoneOffset.UTC);

    private final UserDirectory users =
            new UserDirectory() {
                @Override
                public boolean isEmailVerified(UUID userId) {
                    return true;
                }

                @Override
                public boolean canLeadSessions(UUID userId) {
                    return userId.equals(ANA) || userId.equals(BEA);
                }

                @Override
                public List<UserSummary> summaries(Collection<UUID> ids) {
                    return List.of();
                }
            };

    private ScheduleSessionService scheduler() {
        rooms.stored.putIfAbsent(new RoomId(UUID.nameUUIDFromBytes("q".getBytes())), new Room(new RoomId(UUID.nameUUIDFromBytes("q".getBytes())), "Sala Q", 8));
        return new ScheduleSessionService(sessions, activities, rooms, events::add, users, clock, series);
    }

    private SeriesExtensionService extender() {
        return new SeriesExtensionService(sessions, series, rooms, events::add, clock);
    }

    private ScheduleSessionCommand typed(UUID who, String name, Instant startsAt, Recurrence recurrence) {
        return new ScheduleSessionCommand(null, null, who, startsAt, null, "Trae una esterilla", recurrence, name, 60);
    }

    private void daysPass(long days) {
        clock = Clock.fixed(clock.instant().plus(Duration.ofDays(days)), ZoneOffset.UTC);
    }

    @Test
    void aTypedNameCreatesTheInstructorsActivityInTheOnlyRoom() {
        var ids = scheduler().schedule(typed(ANA, "  Ioga Vinyasa ", START, null));

        var session = sessions.stored.get(ids);
        var activity = activities.findById(session.activityId()).orElseThrow();
        assertThat(activity.name()).isEqualTo("Ioga Vinyasa");
        assertThat(activity.ownerId()).isEqualTo(ANA);
        assertThat(activity.defaultCapacity()).isEqualTo(8);
        assertThat(session.duration()).isEqualTo(Duration.ofMinutes(60));
        assertThat(session.roomId()).isEqualTo(rooms.findAll().getFirst().id());
    }

    @Test
    void theSameNameTypedAgainIsTheSameActivityIgnoringCase() {
        var first = sessions.stored.get(scheduler().schedule(typed(ANA, "Ioga Vinyasa", START, null)));
        var second = sessions.stored.get(scheduler().schedule(typed(ANA, "ioga vinyasa", START.plus(Duration.ofDays(7)), null)));

        assertThat(second.activityId()).isEqualTo(first.activityId());
        assertThat(activities.findAll()).hasSize(1);
    }

    @Test
    void anotherInstructorTypingTheSameNameGetsTheirOwnActivity() {
        var ana = sessions.stored.get(scheduler().schedule(typed(ANA, "Ioga", START, null)));
        var bea = sessions.stored.get(scheduler().schedule(typed(BEA, "Ioga", START.plus(Duration.ofDays(1)), null)));

        assertThat(bea.activityId()).isNotEqualTo(ana.activityId());
        assertThat(activities.findAll()).hasSize(2);
    }

    @Test
    void aBlankOrTooLongNameIsRefused() {
        assertThatThrownBy(() -> scheduler().schedule(typed(ANA, "   ", START, null))).isInstanceOf(RuleViolationException.class);
        assertThatThrownBy(() -> scheduler().schedule(typed(ANA, "x".repeat(101), START, null))).isInstanceOf(RuleViolationException.class);
    }

    @Test
    void theRequestedLengthWinsOverTheActivitiesUsualOne() {
        scheduler().schedule(typed(ANA, "Ioga", START, null));
        var longer = new ScheduleSessionCommand(null, null, ANA, START.plus(Duration.ofDays(7)), null, null, null, "Ioga", 90);

        var session = sessions.stored.get(scheduler().schedule(longer));

        assertThat(session.duration()).isEqualTo(Duration.ofMinutes(90));
        assertThat(activities.findAll().getFirst().duration()).isEqualTo(Duration.ofMinutes(60));
    }

    @Test
    void openEndedSeriesKeepsOnlyTheHorizonOnTheCalendarAndIsRegistered() {
        var ids = scheduler().scheduleAll(typed(ANA, "Ioga", START, new Recurrence(Recurrence.Kind.WEEKLY, null, null)));

        assertThat(ids).hasSize(27);
        assertThat(series.openEnded()).singleElement().satisfies(s -> {
            assertThat(s.kind()).isEqualTo(Recurrence.Kind.WEEKLY);
            assertThat(s.firstStartsAt()).isEqualTo(START);
        });
    }

    @Test
    void aProposalSaysItNeverEnds() {
        scheduler().propose(typed(ANA, "Ioga", START, new Recurrence(Recurrence.Kind.WEEKLY, null, null)));

        assertThat(events).filteredOn(SessionsProposed.class::isInstance).singleElement()
                .satisfies(e -> assertThat(((SessionsProposed) e).openEnded()).isTrue());
    }

    @Test
    void aFixedSeriesIsNotExtended() {
        scheduler().scheduleAll(typed(ANA, "Ioga", START, new Recurrence(Recurrence.Kind.WEEKLY, 4, null)));
        daysPass(200);

        assertThat(extender().extendAll()).isZero();
    }

    @Test
    void timePassingBringsTheNextSessionsOntoTheCalendar() {
        var ids = scheduler().scheduleAll(typed(ANA, "Ioga", START, new Recurrence(Recurrence.Kind.WEEKLY, null, null)));
        events.clear();
        daysPass(28);

        int added = extender().extendAll();

        assertThat(added).isEqualTo(4);
        var all = sessions.stored.values().stream().filter(s -> s.seriesId() != null).sorted(java.util.Comparator.comparing(Session::startsAt)).toList();
        assertThat(all).hasSize(ids.size() + 4);
        assertThat(all.getLast().startsAt().atZone(java.time.ZoneId.of("Europe/Madrid")).toLocalTime()).isEqualTo(java.time.LocalTime.of(18, 30));
        assertThat(all.getLast().instructions()).isEqualTo("Trae una esterilla");
        assertThat(all.getLast().status()).isEqualTo(SessionStatus.SCHEDULED);
        assertThat(events).filteredOn(SessionScheduled.class::isInstance).hasSize(4);
        assertThat(extender().extendAll()).as("nothing new the same day").isZero();
    }

    @Test
    void aProposalStillWaitingIsNotExtended() {
        scheduler().propose(typed(ANA, "Ioga", START, new Recurrence(Recurrence.Kind.WEEKLY, null, null)));
        daysPass(28);

        assertThat(extender().extendAll()).isZero();
    }

    @Test
    void aCancelledSeriesStopsGrowing() {
        var ids = scheduler().scheduleAll(typed(ANA, "Ioga", START, new Recurrence(Recurrence.Kind.WEEKLY, null, null)));
        new CancelSessionService(sessions, events::add, clock).cancel(ids.getFirst(), SessionScope.THIS_AND_FOLLOWING);
        daysPass(60);

        assertThat(extender().extendAll()).isZero();
    }

    @Test
    void aDateTakenByAnotherSessionIsSkippedNotDoubleBooked() {
        scheduler().scheduleAll(typed(ANA, "Ioga", START, new Recurrence(Recurrence.Kind.WEEKLY, null, null)));
        // Somebody else takes the room on a Monday that is not on the calendar yet
        var taken = Instant.parse("2027-07-19T16:30:00Z"); // 18:30 Madrid summer time, the first date not yet on the calendar
        scheduler().schedule(typed(BEA, "Pilates", taken, null));
        daysPass(28);

        extender().extendAll();

        assertThat(sessions.stored.values().stream().filter(s -> s.startsAt().equals(taken))).hasSize(1);
    }
}
