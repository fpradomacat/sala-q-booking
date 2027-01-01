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
            new Activity(ActivityId.newId(), INSTRUCTOR, "Vinyasa Yoga", "", 6, Duration.ofMinutes(75));

    private final Set<UUID> instructors = new HashSet<>(Set.of(INSTRUCTOR));

    private final InMemoryRepositories.Series series = new InMemoryRepositories.Series();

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
                        Clock.fixed(NOW, ZoneOffset.UTC),
                        series);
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

    // --- series and conflicts ---------------------------------------------------------

    private static final Instant MONDAY_19 = Instant.parse("2027-01-11T18:00:00Z"); // 19:00 in Madrid

    private ScheduleSessionCommand series(RoomId where, UUID who, Instant start, int count) {
        return new ScheduleSessionCommand(
                yoga.id(), where, who, start, null, null,
                new cat.salaq.booking.scheduling.domain.Recurrence(
                        cat.salaq.booking.scheduling.domain.Recurrence.Kind.WEEKLY, count, null));
    }

    @Test
    void aWeeklySeriesCreatesEverySessionTiedTogetherAndAnnouncesEach() {
        var ids = service.scheduleAll(series(room.id(), INSTRUCTOR, MONDAY_19, 4));

        assertThat(ids).hasSize(4);
        var created = ids.stream().map(sessions.stored::get).toList();
        assertThat(created).extracting(cat.salaq.booking.scheduling.domain.Session::seriesId).doesNotContainNull().containsOnly(created.getFirst().seriesId());
        assertThat(created).extracting(cat.salaq.booking.scheduling.domain.Session::startsAt)
                .containsExactly(MONDAY_19, MONDAY_19.plus(Duration.ofDays(7)), MONDAY_19.plus(Duration.ofDays(14)), MONDAY_19.plus(Duration.ofDays(21)));
        assertThat(publishedEvents).hasSize(4);
    }

    @Test
    void aSingleSessionBelongsToNoSeries() {
        var id = service.schedule(new ScheduleSessionCommand(yoga.id(), room.id(), INSTRUCTOR, MONDAY_19, null));

        assertThat(sessions.stored.get(id).seriesId()).isNull();
    }

    @Test
    void oneClashingDateRejectsTheWholeSeriesAndNamesIt() {
        // Someone else already uses the room on the third Monday.
        var other = UUID.randomUUID();
        instructors.add(other);
        service.schedule(new ScheduleSessionCommand(yoga.id(), room.id(), other, MONDAY_19.plus(Duration.ofDays(14)), null));
        var before = sessions.stored.size();
        publishedEvents.clear();

        assertThatThrownBy(() -> service.scheduleAll(series(room.id(), INSTRUCTOR, MONDAY_19, 4)))
                .isInstanceOfSatisfying(SchedulingConflictException.class, e ->
                        assertThat(e.conflicts())
                                .containsExactly(new SchedulingConflictException.Conflict(
                                        MONDAY_19.plus(Duration.ofDays(14)), SchedulingConflictException.Cause.ROOM)));

        assertThat(sessions.stored).hasSize(before);
        assertThat(publishedEvents).isEmpty();
    }

    @Test
    void anInstructorCannotBeInTwoRoomsAtOnce() {
        var otherRoom = new Room(new RoomId(UUID.randomUUID()), "Sala B", 8);
        rooms.stored.put(otherRoom.id(), otherRoom);
        service.schedule(new ScheduleSessionCommand(yoga.id(), room.id(), INSTRUCTOR, MONDAY_19, null));

        assertThatThrownBy(() -> service.schedule(new ScheduleSessionCommand(yoga.id(), otherRoom.id(), INSTRUCTOR, MONDAY_19.plus(Duration.ofMinutes(30)), null)))
                .isInstanceOfSatisfying(SchedulingConflictException.class, e ->
                        assertThat(e.conflicts()).extracting(SchedulingConflictException.Conflict::cause)
                                .containsExactly(SchedulingConflictException.Cause.INSTRUCTOR));
    }

    @Test
    void backToBackSessionsAndCancelledOnesDoNotClash() {
        var first = service.schedule(new ScheduleSessionCommand(yoga.id(), room.id(), INSTRUCTOR, MONDAY_19, null));

        // Starts exactly when the 75-minute first one ends.
        service.schedule(new ScheduleSessionCommand(yoga.id(), room.id(), INSTRUCTOR, MONDAY_19.plus(Duration.ofMinutes(75)), null));

        var cancelled = sessions.stored.get(first).cancel(NOW);
        sessions.save(cancelled);
        service.schedule(new ScheduleSessionCommand(yoga.id(), room.id(), INSTRUCTOR, MONDAY_19, null));
    }

    @Test
    void cancellingFromThisOneOnLeavesTheEarlierOnesAlone() {
        var ids = service.scheduleAll(series(room.id(), INSTRUCTOR, MONDAY_19, 4));
        var cancel = new CancelSessionService(sessions, publishedEvents::add, Clock.fixed(NOW, ZoneOffset.UTC));
        publishedEvents.clear();

        cancel.cancel(ids.get(1), SessionScope.THIS_AND_FOLLOWING);

        assertThat(ids.stream().map(id -> sessions.stored.get(id).status()).toList())
                .containsExactly(
                        cat.salaq.booking.scheduling.domain.SessionStatus.SCHEDULED,
                        cat.salaq.booking.scheduling.domain.SessionStatus.CANCELLED,
                        cat.salaq.booking.scheduling.domain.SessionStatus.CANCELLED,
                        cat.salaq.booking.scheduling.domain.SessionStatus.CANCELLED);
        assertThat(publishedEvents).hasSize(3);
    }

    @Test
    void cancellingOnlyThisOneTouchesNoOtherSession() {
        var ids = service.scheduleAll(series(room.id(), INSTRUCTOR, MONDAY_19, 3));
        new CancelSessionService(sessions, publishedEvents::add, Clock.fixed(NOW, ZoneOffset.UTC)).cancel(ids.get(1));

        assertThat(sessions.stored.get(ids.get(0)).status()).isEqualTo(cat.salaq.booking.scheduling.domain.SessionStatus.SCHEDULED);
        assertThat(sessions.stored.get(ids.get(2)).status()).isEqualTo(cat.salaq.booking.scheduling.domain.SessionStatus.SCHEDULED);
    }

    @Test
    void indicationsAndCapacityChangeForThisAndFollowingOnly_andOnlyByAdminOrTheOwnInstructor() {
        var ids = service.scheduleAll(series(room.id(), INSTRUCTOR, MONDAY_19, 3));
        var clock = Clock.fixed(NOW, ZoneOffset.UTC);
        var admin = new Requester(UUID.randomUUID(), true, false);
        var stranger = new Requester(UUID.randomUUID(), false, true);

        new ChangeSessionInstructionsService(sessions, clock)
                .change(ids.get(1), "  Bring a mat  ", admin, SessionScope.THIS_AND_FOLLOWING);
        new ChangeSessionCapacityService(sessions, rooms, publishedEvents::add, clock)
                .change(ids.get(1), 3, new Requester(INSTRUCTOR, false, true), SessionScope.THIS_AND_FOLLOWING);

        assertThat(ids.stream().map(id -> sessions.stored.get(id).instructions()).toList())
                .containsExactly(null, "Bring a mat", "Bring a mat");
        assertThat(ids.stream().map(id -> sessions.stored.get(id).capacity()).toList()).containsExactly(6, 3, 3);
        assertThatThrownBy(() -> new ChangeSessionInstructionsService(sessions, clock)
                        .change(ids.get(1), "x", stranger, SessionScope.THIS_AND_FOLLOWING))
                .isInstanceOf(ForbiddenException.class);
    }

    // --- proposals ---------------------------------------------------------------------

    private ResolveProposalService resolver() {
        return new ResolveProposalService(sessions, activities, rooms, publishedEvents::add, Clock.fixed(NOW, ZoneOffset.UTC), series);
    }

    private static final cat.salaq.booking.scheduling.domain.SessionStatus PENDING =
            cat.salaq.booking.scheduling.domain.SessionStatus.PENDING_APPROVAL;

    @Test
    void aProposalIsPendingKeepsTheInstructorsCapacityAndAnnouncesNothingToBooking() {
        var ids = service.propose(new ScheduleSessionCommand(yoga.id(), room.id(), INSTRUCTOR, MONDAY_19, 3, "Bring a mat",
                new cat.salaq.booking.scheduling.domain.Recurrence(cat.salaq.booking.scheduling.domain.Recurrence.Kind.WEEKLY, 2, null)));

        var created = ids.stream().map(sessions.stored::get).toList();
        assertThat(created).extracting(cat.salaq.booking.scheduling.domain.Session::status).containsOnly(PENDING);
        assertThat(created).extracting(cat.salaq.booking.scheduling.domain.Session::proposedBy).containsOnly(INSTRUCTOR);
        assertThat(created).extracting(cat.salaq.booking.scheduling.domain.Session::capacity).containsOnly(3);
        assertThat(publishedEvents).singleElement().isInstanceOf(cat.salaq.booking.scheduling.SessionsProposed.class);
    }

    @Test
    void aPendingProposalAlreadyHoldsItsSlot() {
        service.propose(new ScheduleSessionCommand(yoga.id(), room.id(), INSTRUCTOR, MONDAY_19, null));
        var other = UUID.randomUUID();
        instructors.add(other);

        assertThatThrownBy(() -> service.schedule(new ScheduleSessionCommand(yoga.id(), room.id(), other, MONDAY_19, null)))
                .isInstanceOf(SchedulingConflictException.class);
    }

    @Test
    void confirmingASeriesPublishesEverySessionAndTellsTheInstructor() {
        var ids = service.propose(series(room.id(), INSTRUCTOR, MONDAY_19, 3));
        publishedEvents.clear();

        resolver().confirm(ids.get(1)); // any session of the series decides all of them

        assertThat(ids.stream().map(id -> sessions.stored.get(id).status()).toList())
                .containsOnly(cat.salaq.booking.scheduling.domain.SessionStatus.SCHEDULED);
        assertThat(publishedEvents.stream().filter(SessionScheduled.class::isInstance)).hasSize(3);
        assertThat(publishedEvents).anySatisfy(e -> assertThat(e).isEqualTo(
                new cat.salaq.booking.scheduling.ProposalResolved(INSTRUCTOR, "Vinyasa Yoga",
                        ids.stream().map(id -> sessions.stored.get(id).startsAt()).toList(), true, null, false, java.time.Duration.ofMinutes(75))));
    }

    @Test
    void rejectingNeedsAReasonFreesTheSlotAndTellsTheInstructorWhy() {
        var ids = service.propose(series(room.id(), INSTRUCTOR, MONDAY_19, 2));
        publishedEvents.clear();

        assertThatThrownBy(() -> resolver().reject(ids.getFirst(), "  "))
                .isInstanceOf(RuleViolationException.class);
        resolver().reject(ids.getFirst(), "  Room is closed that week ");

        assertThat(ids.stream().map(id -> sessions.stored.get(id)).toList())
                .allSatisfy(s -> {
                    assertThat(s.status()).isEqualTo(cat.salaq.booking.scheduling.domain.SessionStatus.REJECTED);
                    assertThat(s.rejectionReason()).isEqualTo("Room is closed that week");
                });
        assertThat(publishedEvents).singleElement().isInstanceOfSatisfying(
                cat.salaq.booking.scheduling.ProposalResolved.class,
                e -> { assertThat(e.confirmed()).isFalse(); assertThat(e.reason()).isEqualTo("Room is closed that week"); });
        // The slot is free again.
        service.schedule(new ScheduleSessionCommand(yoga.id(), room.id(), INSTRUCTOR, MONDAY_19, null));
    }

    @Test
    void aDecidedProposalCannotBeDecidedAgain() {
        var id = service.propose(new ScheduleSessionCommand(yoga.id(), room.id(), INSTRUCTOR, MONDAY_19, null)).getFirst();
        resolver().confirm(id);

        assertThatThrownBy(() -> resolver().reject(id, "late")).isInstanceOf(RuleViolationException.class);
        assertThatThrownBy(() -> resolver().confirm(id)).isInstanceOf(RuleViolationException.class);
    }

    @Test
    void onlyTheProposerOrAnAdminCanWithdraw_andNobodyIsToldAboutBookings() {
        var ids = service.propose(series(room.id(), INSTRUCTOR, MONDAY_19, 2));
        publishedEvents.clear();

        assertThatThrownBy(() -> resolver().withdraw(ids.getFirst(), new Requester(UUID.randomUUID(), false, true)))
                .isInstanceOf(ForbiddenException.class);
        resolver().withdraw(ids.getFirst(), new Requester(INSTRUCTOR, false, true));

        assertThat(ids.stream().map(id -> sessions.stored.get(id).status()).toList())
                .containsOnly(cat.salaq.booking.scheduling.domain.SessionStatus.CANCELLED);
        assertThat(publishedEvents).isEmpty();
    }

    @Test
    void proposalsNeverShowInThePublicListing() {
        service.propose(new ScheduleSessionCommand(yoga.id(), room.id(), INSTRUCTOR, MONDAY_19, null));
        var listing = new ListSessionsService(sessions, activities, new UserDirectory() {
            public boolean isEmailVerified(UUID userId) { return true; }
            public boolean canLeadSessions(UUID userId) { return true; }
            public java.util.List<UserSummary> summaries(java.util.Collection<UUID> userIds) { return java.util.List.of(); }
        }, InMemoryRepositories.photoService(new InMemoryRepositories.Photos(), activities)).list(NOW, NOW.plus(Duration.ofDays(30)));

        assertThat(listing).isEmpty();
    }
}
