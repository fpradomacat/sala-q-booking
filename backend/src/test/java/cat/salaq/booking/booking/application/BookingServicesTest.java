package cat.salaq.booking.booking.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cat.salaq.booking.booking.BookingNotice;
import cat.salaq.booking.booking.domain.BookingPolicy;
import cat.salaq.booking.booking.domain.BookingStatus;
import cat.salaq.booking.booking.domain.RuleViolationException;
import cat.salaq.booking.scheduling.SessionCancelled;
import cat.salaq.booking.scheduling.SessionScheduled;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionOperations;

class BookingServicesTest {

    private static final Instant NOW = Instant.parse("2027-01-10T10:00:00Z");
    private static final Instant STARTS = NOW.plus(Duration.ofDays(3));

    private final InMemorySessionBookings repo = new InMemorySessionBookings();
    private final java.util.List<Object> events = new java.util.ArrayList<>();
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    private final TransactionalRetry retry = new TransactionalRetry(TransactionOperations.withoutTransaction());
    private final java.util.Set<UUID> unverified = new java.util.HashSet<>();
    private final cat.salaq.booking.identity.UserDirectory directory =
            new cat.salaq.booking.identity.UserDirectory() {
                @Override
                public boolean isEmailVerified(UUID userId) {
                    return !unverified.contains(userId);
                }

                @Override
                public boolean canLeadSessions(UUID userId) {
                    return false;
                }

                @Override
                public java.util.List<cat.salaq.booking.identity.UserSummary> summaries(java.util.Collection<UUID> userIds) {
                    return userIds.stream()
                            .map(id -> new cat.salaq.booking.identity.UserSummary(id, "P", "p@example.com", null, "P", "ca"))
                            .toList();
                }
            };
    private final BookSessionService book = new BookSessionService(repo, retry, BookingPolicy.defaults(), clock, directory, events::add);
    private final CancelBookingService cancel = new CancelBookingService(repo, retry, BookingPolicy.defaults(), clock, events::add);
    private final EnrolClientService enrol = new EnrolClientService(repo, directory, retry, clock, events::add);
    private final ListMyBookingsService mine = new ListMyBookingsService(
            repo, id -> java.util.Optional.of(new cat.salaq.booking.scheduling.SessionLookup.SessionInfo("Yoga", STARTS)));
    private final SessionViewUpdater updater = new SessionViewUpdater(repo, BookingPolicy.defaults(), clock, events::add);

    private final UUID sessionId = UUID.randomUUID();
    private final UUID instructor = UUID.randomUUID();
    private final UUID ana = UUID.randomUUID();
    private final UUID ben = UUID.randomUUID();

    @BeforeEach
    void aSessionWithOneSpot() {
        updater.on(new SessionScheduled(sessionId, instructor, STARTS, 1, 3));
    }

    // --- the session view follows scheduling's events --------------------------------

    @Test
    void aClientWhoHasNotConfirmedTheirEmailCannotBook() {
        unverified.add(ana);

        assertThatThrownBy(() -> book.book(sessionId, ana)).isInstanceOf(EmailNotVerifiedException.class);
        assertThat(repo.stored.get(sessionId).bookings()).isEmpty();
    }

    @Test
    void scheduledSessionsBecomeBookable() {
        assertThat(repo.stored.get(sessionId).capacity()).isEqualTo(1);
    }

    @Test
    void hearingTheSameScheduledEventTwiceKeepsTheBookings() {
        book.book(sessionId, ana);

        updater.on(new SessionScheduled(sessionId, instructor, STARTS, 1, 3));

        assertThat(repo.stored.get(sessionId).confirmedCount()).isEqualTo(1);
    }

    @Test
    void aCancelledSessionCancelsItsBookingsByTheStudio() {
        book.book(sessionId, ana);
        book.book(sessionId, ben);

        updater.on(new SessionCancelled(sessionId));

        assertThat(mine.list(ana)).extracting(MyBooking::status).containsExactly(BookingStatus.CANCELLED_BY_STUDIO);
        assertThat(mine.list(ben)).extracting(MyBooking::status).containsExactly(BookingStatus.CANCELLED_BY_STUDIO);
        assertThatThrownBy(() -> book.book(sessionId, UUID.randomUUID())).isInstanceOf(RuleViolationException.class);
    }

    @Test
    void cancellingAnUnknownSessionIsIgnored() {
        updater.on(new SessionCancelled(UUID.randomUUID())); // no exception
    }

    // --- booking ------------------------------------------------------------------------

    @Test
    void bookingAnUnknownSessionFails() {
        assertThatThrownBy(() -> book.book(UUID.randomUUID(), ana)).isInstanceOf(NotFoundException.class);
    }

    /** What people were told about changes to their place, leaving out the confirmation of booking itself (or of joining the queue). */
    private java.util.List<Object> told() {
        return events.stream()
                .filter(e -> !(e instanceof BookingNotice n && (n.kind() == BookingNotice.Kind.BOOKED || n.kind() == BookingNotice.Kind.WAITLISTED)))
                .toList();
    }

    @Test
    void aConfirmedBookingAndAWaitingListEntryEachAnnounceThemselves() {
        book.book(sessionId, ana);
        book.book(sessionId, ben);

        assertThat(events).filteredOn(e -> e instanceof cat.salaq.booking.booking.BookingNotice)
                .extracting(e -> ((cat.salaq.booking.booking.BookingNotice) e).kind())
                .containsExactly(
                        cat.salaq.booking.booking.BookingNotice.Kind.BOOKED,
                        cat.salaq.booking.booking.BookingNotice.Kind.WAITLISTED);
    }

    @Test
    void theSecondClientWaitsAndIsListedAsWaiting() {
        assertThat(book.book(sessionId, ana).status()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(book.book(sessionId, ben).status()).isEqualTo(BookingStatus.WAITLISTED);

        assertThat(mine.list(ben)).extracting(MyBooking::status).containsExactly(BookingStatus.WAITLISTED);
    }

    @Test
    void availabilityCountsConfirmedAndWaitingWithinTheRange() {
        book.book(sessionId, ana);
        book.book(sessionId, ben);
        var availability = new ListAvailabilityService(repo);

        assertThat(availability.list(STARTS.minusSeconds(60), STARTS.plusSeconds(60)))
                .containsExactly(new SessionAvailability(sessionId, 1, 1));
        assertThat(availability.list(STARTS.plusSeconds(60), STARTS.plusSeconds(120))).isEmpty();
        assertThatThrownBy(() -> availability.list(STARTS, STARTS)).isInstanceOf(IllegalArgumentException.class);
    }

    // --- cancelling ---------------------------------------------------------------------

    @Test
    void cancellingPromotesTheNextClient() {
        var anas = book.book(sessionId, ana);
        var bens = book.book(sessionId, ben);

        var promoted = cancel.cancel(anas.id(), new Requester(ana, false));

        assertThat(promoted).hasValueSatisfying(b -> assertThat(b.id()).isEqualTo(bens.id()));
        assertThat(mine.list(ben)).extracting(MyBooking::status).containsExactly(BookingStatus.CONFIRMED);
        assertThat(mine.list(ana)).extracting(MyBooking::status).containsExactly(BookingStatus.CANCELLED);
    }

    @Test
    void aClientCannotCancelSomeoneElsesBookingAndCannotTellItExists() {
        var anas = book.book(sessionId, ana);

        assertThatThrownBy(() -> cancel.cancel(anas.id(), new Requester(ben, false)))
                .isInstanceOf(NotFoundException.class);
        assertThat(mine.list(ana)).extracting(MyBooking::status).containsExactly(BookingStatus.CONFIRMED);
    }

    @Test
    void anAdminCanCancelAnyBooking() {
        var anas = book.book(sessionId, ana);

        cancel.cancel(anas.id(), new Requester(UUID.randomUUID(), true));

        assertThat(mine.list(ana)).extracting(MyBooking::status).containsExactly(BookingStatus.CANCELLED);
    }

    @Test
    void cancellingAnUnknownBookingFails() {
        assertThatThrownBy(() -> cancel.cancel(cat.salaq.booking.booking.domain.BookingId.newId(), new Requester(ana, false)))
                .isInstanceOf(NotFoundException.class);
    }

    // --- concurrent changes -------------------------------------------------------------

    @Test
    void aConflictIsRetriedOnFreshDataUntilItSucceeds() {
        repo.conflictsToThrow = 3;

        var booking = book.book(sessionId, ana);

        assertThat(booking.status()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(repo.saveCalls).isEqualTo(1 /* scheduled */ + 4);
        assertThat(repo.stored.get(sessionId).confirmedCount()).isEqualTo(1);
    }

    @Test
    void persistentConflictsEventuallyGiveUp() {
        repo.conflictsToThrow = Integer.MAX_VALUE;

        assertThatThrownBy(() -> book.book(sessionId, ana)).isInstanceOf(ConcurrentBookingUpdateException.class);
        assertThat(repo.stored.get(sessionId).bookings()).isEmpty();
    }

    // --- what people are told ----------------------------------------------------------

    private static BookingNotice notice(BookingNotice.Kind kind, UUID session, UUID client) {
        return new BookingNotice(kind, session, client);
    }

    @Test
    void thePersonWhoMovesUpFromTheWaitingListIsToldAndTheOneWhoCancelledToo() {
        var anas = book.book(sessionId, ana);
        book.book(sessionId, ben);

        cancel.cancel(anas.id(), new Requester(ana, false));

        assertThat(told())
                .containsExactlyInAnyOrder(
                        notice(BookingNotice.Kind.PROMOTED_FROM_WAITLIST, sessionId, ben),
                        notice(BookingNotice.Kind.CANCELLED_BY_CLIENT, sessionId, ana));
    }

    @Test
    void aPersonWhoCancelsThemselvesIsToldItWentThrough() {
        var anas = book.book(sessionId, ana);

        cancel.cancel(anas.id(), new Requester(ana, false));

        assertThat(told()).containsExactly(notice(BookingNotice.Kind.CANCELLED_BY_CLIENT, sessionId, ana));
    }

    @Test
    void theInstructorOfTheSessionCanPutPeopleInAndTakeThemOut() {
        var requester = new Requester(instructor, false, true);

        var booking = enrol.enrol(sessionId, ana, requester);
        enrol.enrol(sessionId, ben, requester); // above capacity 1, up to what the room holds

        assertThat(repo.stored.get(sessionId).confirmedCount()).isEqualTo(2);
        cancel.cancel(booking.id(), requester);
        assertThat(repo.stored.get(sessionId).confirmedCount()).isEqualTo(1);
        assertThat(events).contains(notice(BookingNotice.Kind.REMOVED_BY_STUDIO, sessionId, ana));
    }

    @Test
    void anotherInstructorOrAClientCannotManageTheRoster() {
        var booking = enrol.enrol(sessionId, ana, new Requester(UUID.randomUUID(), true));
        var otherInstructor = new Requester(UUID.randomUUID(), false, true);

        assertThatThrownBy(() -> enrol.enrol(sessionId, ben, otherInstructor)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> enrol.enrol(sessionId, ben, new Requester(ben, false))).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> cancel.cancel(booking.id(), otherInstructor)).isInstanceOf(NotFoundException.class);
        assertThat(repo.stored.get(sessionId).confirmedCount()).isEqualTo(1);
    }

    @Test
    void aPersonRemovedByAnAdminIsTold() {
        var anas = book.book(sessionId, ana);

        cancel.cancel(anas.id(), new Requester(UUID.randomUUID(), true));

        assertThat(told()).containsExactly(notice(BookingNotice.Kind.REMOVED_BY_STUDIO, sessionId, ana));
    }

    @Test
    void everyoneWithAPlaceIsToldWhenTheSessionIsCancelled() {
        book.book(sessionId, ana);
        book.book(sessionId, ben); // waiting

        updater.on(new SessionCancelled(sessionId));

        assertThat(told())
                .containsExactlyInAnyOrder(
                        notice(BookingNotice.Kind.SESSION_CANCELLED, sessionId, ana),
                        notice(BookingNotice.Kind.SESSION_CANCELLED, sessionId, ben));
    }

    @Test
    void peopleMovedUpByALargerCapacityAreTold() {
        book.book(sessionId, ana);
        book.book(sessionId, ben); // waiting: capacity is 1

        updater.on(new cat.salaq.booking.scheduling.SessionCapacityChanged(sessionId, 2));

        assertThat(told()).containsExactly(notice(BookingNotice.Kind.PROMOTED_FROM_WAITLIST, sessionId, ben));
    }

    @Test
    void myBookingsNameTheActivityAndShowMyPlaceInTheQueue() {
        book.book(sessionId, ana);
        var bens = book.book(sessionId, ben);
        var third = UUID.randomUUID();
        book.book(sessionId, third);

        assertThat(mine.list(ana)).singleElement().satisfies(b -> {
            assertThat(b.activityName()).isEqualTo("Yoga");
            assertThat(b.waitlistPosition()).isNull();
        });
        assertThat(mine.list(ben)).singleElement().satisfies(b -> assertThat(b.waitlistPosition()).isEqualTo(1));
        assertThat(mine.list(third)).singleElement().satisfies(b -> assertThat(b.waitlistPosition()).isEqualTo(2));

        cancel.cancel(bens.id(), new Requester(ben, false));
        assertThat(mine.list(third)).singleElement().satisfies(b -> assertThat(b.waitlistPosition()).isEqualTo(1));
    }
}
