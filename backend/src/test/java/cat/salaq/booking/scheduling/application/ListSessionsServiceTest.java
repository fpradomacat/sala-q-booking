package cat.salaq.booking.scheduling.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cat.salaq.booking.scheduling.domain.Activity;
import cat.salaq.booking.scheduling.domain.ActivityId;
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

class ListSessionsServiceTest {

    private static final Instant MONDAY = Instant.parse("2027-01-11T00:00:00Z");

    private final InMemoryRepositories.Sessions sessions = new InMemoryRepositories.Sessions();
    private final InMemoryRepositories.Activities activities = new InMemoryRepositories.Activities();
    private final Activity yoga =
            new Activity(ActivityId.newId(), java.util.UUID.randomUUID(), "Vinyasa Yoga", "", 6, Duration.ofHours(1));
    private final Activity breathwork =
            new Activity(ActivityId.newId(), java.util.UUID.randomUUID(), "Breathwork", "", 8, Duration.ofHours(1));

    private ListSessionsService service;

    private final cat.salaq.booking.identity.UserDirectory coaches =
            new cat.salaq.booking.identity.UserDirectory() {
                @Override
                public boolean canLeadSessions(UUID userId) {
                    return true;
                }

                @Override
                public boolean isEmailVerified(UUID userId) {
                    return true;
                }

                @Override
                public java.util.List<cat.salaq.booking.identity.UserSummary> summaries(
                        java.util.Collection<UUID> userIds) {
                    return userIds.stream()
                            .map(id -> new cat.salaq.booking.identity.UserSummary(id, "Coach Clara", "c@example.com"))
                            .toList();
                }
            };

    private final InMemoryRepositories.Photos photos = new InMemoryRepositories.Photos();

    @BeforeEach
    void setUp() {
        activities.save(yoga);
        activities.save(breathwork);
        service = new ListSessionsService(sessions, activities, coaches, InMemoryRepositories.photoService(photos, activities));
    }

    @Test
    void returnsSessionsInTheRangeOrderedByStartWithTheirActivityName() {
        sessions.save(sessionOf(breathwork, MONDAY.plus(Duration.ofHours(20))));
        sessions.save(sessionOf(yoga, MONDAY.plus(Duration.ofHours(9))));

        var result = service.list(MONDAY, MONDAY.plus(Duration.ofDays(7)));

        assertThat(result)
                .extracting(SessionSummary::activityName)
                .containsExactly("Vinyasa Yoga", "Breathwork");
    }

    @Test
    void carriesWhatTheDetailPageNeedsButNeverTheIndicationsThemselves() {
        var withNotes =
                new Session(
                        SessionId.newId(), yoga.id(), new cat.salaq.booking.scheduling.domain.RoomId(UUID.randomUUID()), UUID.randomUUID(),
                        MONDAY, Duration.ofHours(1), 8, SessionStatus.SCHEDULED, "  Bring a mat and fill in the health form.  ");
        sessions.save(withNotes);

        var summary = service.list(MONDAY, MONDAY.plus(Duration.ofDays(1))).getFirst();

        assertThat(summary.instructorName()).isEqualTo("Coach Clara");
        assertThat(summary.activityDescription()).isEqualTo(yoga.description());
        assertThat(summary.hasInstructions()).isTrue();
        assertThat(summary.toString()).doesNotContain("health form");
    }

    @Test
    void includesTheStartOfTheRangeAndExcludesTheEnd() {
        var end = MONDAY.plus(Duration.ofDays(1));
        sessions.save(sessionOf(yoga, MONDAY));
        sessions.save(sessionOf(yoga, end));

        var result = service.list(MONDAY, end);

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().startsAt()).isEqualTo(MONDAY);
    }

    @Test
    void returnsAnEmptyListWhenNothingIsScheduled() {
        assertThat(service.list(MONDAY, MONDAY.plus(Duration.ofDays(7)))).isEmpty();
    }

    @Test
    void rejectsARangeWhereFromIsNotBeforeTo() {
        assertThatThrownBy(() -> service.list(MONDAY, MONDAY))
                .isInstanceOf(RuleViolationException.class);
    }

    @Test
    void rejectsARangeLongerThanTheMaximum() {
        var tooFar = MONDAY.plus(ListSessionsService.MAX_RANGE).plusSeconds(1);

        assertThatThrownBy(() -> service.list(MONDAY, tooFar))
                .isInstanceOf(RuleViolationException.class);
    }

    private static Session sessionOf(Activity activity, Instant startsAt) {
        return sessionOf(activity, startsAt, UUID.randomUUID());
    }

    private static Session sessionOf(Activity activity, Instant startsAt, UUID instructorId) {
        return new Session(
                SessionId.newId(),
                activity.id(),
                new RoomId(UUID.randomUUID()),
                instructorId,
                startsAt,
                activity.duration(),
                activity.defaultCapacity(),
                SessionStatus.SCHEDULED);
    }

    // --- the agenda: upcoming sessions, a page at a time ------------------------------------

    private static Requester admin() {
        return new Requester(UUID.randomUUID(), true, false);
    }

    @Test
    void theAgendaGivesPagesOfUpcomingSessionsSoonestFirstWithTheTotal() {
        for (int day = 0; day < 5; day++) {
            sessions.save(sessionOf(yoga, MONDAY.plus(Duration.ofDays(day))));
        }

        var second = service.upcoming(MONDAY, admin(), null, 1, 2);

        assertThat(second.total()).isEqualTo(5);
        assertThat(second.items()).extracting(SessionSummary::startsAt)
                .containsExactly(MONDAY.plus(Duration.ofDays(2)), MONDAY.plus(Duration.ofDays(3)));
        assertThat(service.upcoming(MONDAY, admin(), null, 2, 2).items()).hasSize(1);
    }

    @Test
    void theAgendaSkipsThePastAndCancelledSessions() {
        sessions.save(sessionOf(yoga, MONDAY.minus(Duration.ofDays(1))));
        sessions.save(sessionOf(yoga, MONDAY.plus(Duration.ofDays(1))).cancel(MONDAY.minus(Duration.ofDays(2))));
        sessions.save(sessionOf(yoga, MONDAY.plus(Duration.ofDays(2))));

        assertThat(service.upcoming(MONDAY, admin(), null, 0, 10).total()).isEqualTo(1);
    }

    @Test
    void anInstructorSeesOnlyTheirOwnSessionsInTheAgenda() {
        var clara = UUID.randomUUID();
        sessions.save(sessionOf(yoga, MONDAY.plus(Duration.ofDays(1)), clara));
        sessions.save(sessionOf(yoga, MONDAY.plus(Duration.ofDays(2))));

        var mine = service.upcoming(MONDAY, new Requester(clara, false, true), null, 0, 10);

        assertThat(mine.total()).isEqualTo(1);
        assertThat(mine.items().getFirst().instructorId()).isEqualTo(clara);
    }

    @Test
    void aClientHasNoAgendaAndTheSizeIsBounded() {
        assertThatThrownBy(() -> service.upcoming(MONDAY, new Requester(UUID.randomUUID(), false, false), null, 0, 10))
                .isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.upcoming(MONDAY, admin(), null, 0, 0)).isInstanceOf(RuleViolationException.class);
        assertThatThrownBy(() -> service.upcoming(MONDAY, admin(), null, -1, 10)).isInstanceOf(RuleViolationException.class);
        assertThatThrownBy(() -> service.upcoming(MONDAY, admin(), null, 0, 101)).isInstanceOf(RuleViolationException.class);
    }

    @Test
    void theAgendaCanBeSearchedByActivityNameIgnoringCaseAndAccents() {
        sessions.save(sessionOf(yoga, MONDAY.plus(Duration.ofDays(1))));
        sessions.save(sessionOf(breathwork, MONDAY.plus(Duration.ofDays(2))));

        assertThat(service.upcoming(MONDAY, admin(), "  YOGA ", 0, 10).items())
                .extracting(SessionSummary::activityName).containsExactly("Vinyasa Yoga");
        assertThat(service.upcoming(MONDAY, admin(), "bréath", 0, 10).items())
                .extracting(SessionSummary::activityName).containsExactly("Breathwork");
        assertThat(service.upcoming(MONDAY, admin(), "pilates", 0, 10).total()).isZero();
        assertThat(service.upcoming(MONDAY, admin(), "", 0, 10).total()).isEqualTo(2);
    }
}
