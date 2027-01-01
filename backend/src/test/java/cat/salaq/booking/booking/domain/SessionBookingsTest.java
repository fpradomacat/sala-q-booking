package cat.salaq.booking.booking.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SessionBookingsTest {

    private static final Instant NOW = Instant.parse("2027-01-10T10:00:00Z");
    private static final Instant STARTS = NOW.plus(Duration.ofDays(3));
    private static final BookingPolicy POLICY = BookingPolicy.defaults(); // 24 h to cancel, 2 h no promotion

    private static UUID client() {
        return UUID.randomUUID();
    }

    private static SessionBookings session(int capacity) {
        return sessionIn(capacity, 8);
    }

    private static SessionBookings sessionIn(int capacity, int roomMax) {
        return SessionBookings.open(UUID.randomUUID(), UUID.randomUUID(), STARTS, capacity, roomMax);
    }

    /** Fills every spot and returns the bookings. */
    private static void fill(SessionBookings session) {
        for (int i = 0; i < session.capacity(); i++) {
            session.book(client(), NOW, POLICY);
        }
    }

    // --- booking ------------------------------------------------------------------

    @Test
    void aClientGetsAConfirmedSpotWhileThereIsRoom() {
        var session = session(2);

        var booking = session.book(client(), NOW, POLICY);

        assertThat(booking.status()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(session.confirmedCount()).isEqualTo(1);
    }

    @Test
    void whenFullTheClientJoinsTheWaitingListInArrivalOrder() {
        var session = session(1);
        session.book(client(), NOW, POLICY);
        var first = session.book(client(), NOW, POLICY);
        var second = session.book(client(), NOW, POLICY);

        assertThat(first.status()).isEqualTo(BookingStatus.WAITLISTED);
        assertThat(session.waitingList()).extracting(Booking::id).containsExactly(first.id(), second.id());
        assertThat(session.confirmedCount()).isEqualTo(1);
    }

    @Test
    void confirmedBookingsNeverExceedCapacity() {
        var session = session(8);

        for (int i = 0; i < 20; i++) {
            session.book(client(), NOW, POLICY);
        }

        assertThat(session.confirmedCount()).isEqualTo(8);
        assertThat(session.waitingList()).hasSize(12);
    }

    @Test
    void theInstructorOfASessionCannotBookOrBeEnrolledInIt() {
        var instructor = UUID.randomUUID();
        var session = SessionBookings.open(UUID.randomUUID(), instructor, STARTS, 5, 8);

        assertThatThrownBy(() -> session.book(instructor, NOW, POLICY)).isInstanceOf(RuleViolationException.class);
        assertThatThrownBy(() -> session.enrol(instructor, NOW)).isInstanceOf(RuleViolationException.class);
        assertThat(session.bookings()).isEmpty();
    }

    @Test
    void theSameClientCannotBookTwice() {
        var session = session(5);
        var ana = client();
        session.book(ana, NOW, POLICY);

        assertThatThrownBy(() -> session.book(ana, NOW, POLICY)).isInstanceOf(AlreadyBookedException.class);
    }

    @Test
    void aClientOnTheWaitingListCannotBookAgainEither() {
        var session = session(1);
        session.book(client(), NOW, POLICY);
        var ana = client();
        session.book(ana, NOW, POLICY);

        assertThatThrownBy(() -> session.book(ana, NOW, POLICY)).isInstanceOf(AlreadyBookedException.class);
    }

    @Test
    void aClientMayBookAgainAfterCancelling() {
        var session = session(5);
        var ana = client();
        var first = session.book(ana, NOW, POLICY);
        session.cancel(first.id(), false, NOW, POLICY);

        var again = session.book(ana, NOW, POLICY);

        assertThat(again.status()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void cannotBookASessionThatStartedOrWasCancelled() {
        var started = session(5);
        assertThatThrownBy(() -> started.book(client(), STARTS, POLICY)).isInstanceOf(RuleViolationException.class);

        var cancelled = session(5);
        cancelled.cancelSession();
        assertThatThrownBy(() -> cancelled.book(client(), NOW, POLICY)).isInstanceOf(RuleViolationException.class);
    }

    @Test
    void aNewcomerDoesNotJumpTheQueueForAFreedSpotThatIsStillBeingHandedOver() {
        // Capacity 1, one waiting. The confirmed client cancels: the waiting one is promoted
        // at once, so the spot is never up for grabs. A newcomer therefore waits.
        var session = session(1);
        var holder = session.book(client(), NOW, POLICY);
        var waiting = session.book(client(), NOW, POLICY);
        session.cancel(holder.id(), false, NOW, POLICY);

        var newcomer = session.book(client(), NOW, POLICY);

        assertThat(session.findByClient(waiting.clientId()).orElseThrow().status()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(newcomer.status()).isEqualTo(BookingStatus.WAITLISTED);
    }

    // --- cancelling and promotion --------------------------------------------------

    @Test
    void cancellingAConfirmedBookingPromotesTheFirstInTheQueue() {
        var session = session(1);
        var holder = session.book(client(), NOW, POLICY);
        var first = session.book(client(), NOW, POLICY);
        var second = session.book(client(), NOW, POLICY);

        var promoted = session.cancel(holder.id(), false, NOW, POLICY);

        assertThat(promoted).hasValueSatisfying(b -> assertThat(b.id()).isEqualTo(first.id()));
        assertThat(session.waitingList()).extracting(Booking::id).containsExactly(second.id());
        assertThat(session.confirmedCount()).isEqualTo(1);
    }

    @Test
    void cancellingWithNobodyWaitingJustFreesTheSpot() {
        var session = session(2);
        var booking = session.book(client(), NOW, POLICY);

        var promoted = session.cancel(booking.id(), false, NOW, POLICY);

        assertThat(promoted).isEmpty();
        assertThat(session.confirmedCount()).isZero();
    }

    @Test
    void leavingTheWaitingListChangesNothingForOthers() {
        var session = session(1);
        session.book(client(), NOW, POLICY);
        var waiting = session.book(client(), NOW, POLICY);

        var promoted = session.cancel(waiting.id(), false, NOW, POLICY);

        assertThat(promoted).isEmpty();
        assertThat(session.confirmedCount()).isEqualTo(1);
        assertThat(session.waitingList()).isEmpty();
    }

    @Test
    void aClientCanCancelUntilTheDeadlineAndNotAfter() {
        var session = session(2);
        var booking = session.book(client(), NOW, POLICY);
        var deadline = STARTS.minus(POLICY.cancellationDeadline());

        // Exactly at the deadline is still fine.
        var other = session.book(client(), NOW, POLICY);
        session.cancel(other.id(), false, deadline, POLICY);

        assertThatThrownBy(() -> session.cancel(booking.id(), false, deadline.plusSeconds(1), POLICY))
                .isInstanceOf(RuleViolationException.class)
                .hasMessageContaining("Too late");
        assertThat(session.confirmedCount()).isEqualTo(1);
    }

    @Test
    void anAdminCanCancelAfterTheDeadline() {
        var session = session(2);
        var booking = session.book(client(), NOW, POLICY);

        session.cancel(booking.id(), true, STARTS.minusSeconds(60), POLICY);

        assertThat(session.confirmedCount()).isZero();
    }

    @Test
    void leavingTheWaitingListIsAlwaysAllowed() {
        var session = session(1);
        session.book(client(), NOW, POLICY);
        var waiting = session.book(client(), NOW, POLICY);

        session.cancel(waiting.id(), false, STARTS.minusSeconds(60), POLICY);

        assertThat(session.waitingList()).isEmpty();
    }

    @Test
    void closeToTheStartNobodyIsPromotedAutomatically() {
        var session = session(1);
        var holder = session.book(client(), NOW, POLICY);
        session.book(client(), NOW, POLICY);
        var lastHours = STARTS.minus(POLICY.promotionCutoff()).plusSeconds(1);

        var promoted = session.cancel(holder.id(), true, lastHours, POLICY);

        assertThat(promoted).isEmpty();
        assertThat(session.confirmedCount()).isZero();
        assertThat(session.waitingList()).hasSize(1);
    }

    @Test
    void inTheLastHoursANewcomerCanTakeTheFreeSpot() {
        var session = session(1);
        var holder = session.book(client(), NOW, POLICY);
        session.book(client(), NOW, POLICY);
        var lastHours = STARTS.minus(POLICY.promotionCutoff()).plusSeconds(1);
        session.cancel(holder.id(), true, lastHours, POLICY);

        var newcomer = session.book(client(), lastHours, POLICY);

        assertThat(newcomer.status()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void cancellingAnAlreadyCancelledBookingIsRejected() {
        var session = session(2);
        var booking = session.book(client(), NOW, POLICY);
        session.cancel(booking.id(), false, NOW, POLICY);

        assertThatThrownBy(() -> session.cancel(booking.id(), false, NOW, POLICY))
                .isInstanceOf(RuleViolationException.class);
    }

    @Test
    void aBookingOfAnotherSessionIsUnknown() {
        var session = session(2);

        assertThatThrownBy(() -> session.cancel(BookingId.newId(), false, NOW, POLICY))
                .isInstanceOf(RuleViolationException.class);
    }

    // --- the studio cancels the session --------------------------------------------

    @Test
    void cancellingTheSessionCancelsEveryActiveBookingWithoutPenalty() {
        var session = session(1);
        var confirmed = session.book(client(), NOW, POLICY);
        var waiting = session.book(client(), NOW, POLICY);
        var left = session.book(client(), NOW, POLICY);
        session.cancel(left.id(), false, NOW, POLICY);

        session.cancelSession();

        assertThat(session.isCancelled()).isTrue();
        var statuses = session.bookings().stream().collect(java.util.stream.Collectors.toMap(Booking::id, Booking::status));
        assertThat(statuses.get(confirmed.id())).isEqualTo(BookingStatus.CANCELLED_BY_STUDIO);
        assertThat(statuses.get(waiting.id())).isEqualTo(BookingStatus.CANCELLED_BY_STUDIO);
        assertThat(statuses.get(left.id())).isEqualTo(BookingStatus.CANCELLED); // keeps its own reason
    }

    @Test
    void aSessionNeedsAtLeastOneSpot() {
        assertThatThrownBy(() -> SessionBookings.open(UUID.randomUUID(), UUID.randomUUID(), STARTS, 0, 8))
                .isInstanceOf(RuleViolationException.class);
    }

    // --- an administrator puts someone in (R9) --------------------------------------

    @Test
    void anAdminCanEnrolSomeoneAboveTheSessionCapacityUpToTheRoomMaximum() {
        var session = sessionIn(2, 3);
        fill(session);

        var extra = session.enrol(client(), NOW);

        assertThat(extra.status()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(session.confirmedCount()).isEqualTo(3); // above the capacity of 2
    }

    @Test
    void theRoomMaximumIsAHardLimitEvenForAdmins() {
        var session = sessionIn(2, 3);
        fill(session);
        session.enrol(client(), NOW);

        assertThatThrownBy(() -> session.enrol(client(), NOW))
                .isInstanceOf(RuleViolationException.class)
                .hasMessageContaining("room is full");
        assertThat(session.confirmedCount()).isEqualTo(3);
    }

    @Test
    void enrolmentDoesNotWaitBehindTheQueue() {
        var session = sessionIn(1, 3);
        session.book(client(), NOW, POLICY);
        session.book(client(), NOW, POLICY); // waiting

        var enrolled = session.enrol(client(), NOW);

        assertThat(enrolled.status()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(session.waitingList()).hasSize(1);
    }

    @Test
    void enrolmentStillRespectsDuplicatesAndClosedSessions() {
        var session = session(5);
        var ana = client();
        session.book(ana, NOW, POLICY);
        assertThatThrownBy(() -> session.enrol(ana, NOW)).isInstanceOf(AlreadyBookedException.class);
        assertThatThrownBy(() -> session.enrol(client(), STARTS)).isInstanceOf(RuleViolationException.class);

        session.cancelSession();
        assertThatThrownBy(() -> session.enrol(client(), NOW)).isInstanceOf(RuleViolationException.class);
    }

    // --- changing the capacity (R8, R11) ----------------------------------------------

    @Test
    void capacityCannotGoBelowTheConfirmedPeople() {
        var session = session(5);
        for (int i = 0; i < 4; i++) {
            session.book(client(), NOW, POLICY);
        }

        assertThatThrownBy(() -> session.changeCapacity(3, NOW, POLICY))
                .isInstanceOf(RuleViolationException.class)
                .hasMessageContaining("4 people already confirmed");
        assertThat(session.capacity()).isEqualTo(5);

        session.changeCapacity(4, NOW, POLICY); // exactly the confirmed number is fine
        assertThat(session.capacity()).isEqualTo(4);
    }

    @Test
    void capacityCannotExceedTheRoomOrBeZero() {
        var session = sessionIn(2, 8);

        assertThatThrownBy(() -> session.changeCapacity(9, NOW, POLICY)).isInstanceOf(RuleViolationException.class);
        assertThatThrownBy(() -> session.changeCapacity(0, NOW, POLICY)).isInstanceOf(RuleViolationException.class);
    }

    @Test
    void aLargerCapacityGivesTheNewSpotsToTheQueueInOrder() {
        var session = session(1);
        session.book(client(), NOW, POLICY);
        var first = session.book(client(), NOW, POLICY);
        var second = session.book(client(), NOW, POLICY);
        var third = session.book(client(), NOW, POLICY);

        var promoted = session.changeCapacity(3, NOW, POLICY);

        assertThat(promoted).extracting(Booking::id).containsExactly(first.id(), second.id());
        assertThat(session.waitingList()).extracting(Booking::id).containsExactly(third.id());
        assertThat(session.confirmedCount()).isEqualTo(3);
    }

    @Test
    void aLargerCapacityCloseToTheStartDoesNotPromoteAutomatically() {
        var session = session(1);
        session.book(client(), NOW, POLICY);
        session.book(client(), NOW, POLICY);
        var lastHours = STARTS.minus(POLICY.promotionCutoff()).plusSeconds(1);

        var promoted = session.changeCapacity(2, lastHours, POLICY);

        assertThat(promoted).isEmpty();
        assertThat(session.waitingList()).hasSize(1);
    }

    @Test
    void aCancelledSessionCannotChangeCapacity() {
        var session = session(2);
        session.cancelSession();

        assertThatThrownBy(() -> session.changeCapacity(3, NOW, POLICY)).isInstanceOf(RuleViolationException.class);
    }
}
