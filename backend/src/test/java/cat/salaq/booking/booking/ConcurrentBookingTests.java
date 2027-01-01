package cat.salaq.booking.booking;

import cat.salaq.booking.IntegrationTest;
import static org.assertj.core.api.Assertions.assertThat;

import cat.salaq.booking.TestcontainersConfiguration;
import cat.salaq.booking.booking.application.BookSessionService;
import cat.salaq.booking.booking.application.CancelBookingService;
import cat.salaq.booking.booking.application.Requester;
import cat.salaq.booking.booking.application.TransactionalRetry;
import cat.salaq.booking.booking.application.SessionBookingsRepository;
import cat.salaq.booking.booking.domain.Booking;
import cat.salaq.booking.booking.domain.BookingStatus;
import cat.salaq.booking.booking.domain.SessionBookings;
import cat.salaq.booking.booking.domain.BookingPolicy;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.support.TransactionOperations;

/**
 * The capacity rule (R1) under real concurrency, against a real PostgreSQL: many clients
 * act at the same instant and the invariant must still hold. Repeated, because races
 * are not guaranteed to show up in a single run.
 */
@IntegrationTest
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class ConcurrentBookingTests {

    private static final int CAPACITY = 8;

    /** The clients here are bare ids with no account: treat them all as verified. */
    @org.springframework.test.context.bean.override.mockito.MockitoBean cat.salaq.booking.identity.UserDirectory directory;

    @org.junit.jupiter.api.BeforeEach
    void everybodyIsVerified() {
        org.mockito.Mockito.when(directory.isEmailVerified(org.mockito.ArgumentMatchers.any())).thenReturn(true);
    }

    @Autowired BookSessionService book;
    @Autowired CancelBookingService cancel;
    @Autowired SessionBookingsRepository sessions;
    @Autowired TransactionalRetry retry;
    @Autowired TransactionOperations tx;

    private UUID newSession() {
        var id = UUID.randomUUID();
        tx.executeWithoutResult(
                s -> sessions.save(SessionBookings.open(id, UUID.randomUUID(), Instant.now().plus(Duration.ofDays(7)), CAPACITY, 8)));
        return id;
    }

    private SessionBookings load(UUID sessionId) {
        return tx.execute(s -> sessions.findBySessionId(sessionId).orElseThrow());
    }

    /** Runs all tasks at the same moment on separate threads and waits for them. */
    private static <T> List<T> inParallel(List<Callable<T>> tasks) throws Exception {
        var ready = new CountDownLatch(tasks.size());
        var go = new CountDownLatch(1);
        var pool = Executors.newFixedThreadPool(tasks.size());
        try {
            var futures = new ArrayList<java.util.concurrent.Future<T>>();
            for (var task : tasks) {
                futures.add(
                        pool.submit(
                                () -> {
                                    ready.countDown();
                                    go.await();
                                    return task.call();
                                }));
            }
            ready.await();
            go.countDown();
            var results = new ArrayList<T>();
            for (var future : futures) {
                results.add(future.get());
            }
            return results;
        } finally {
            pool.shutdownNow();
        }
    }

    @RepeatedTest(5)
    void twentyClientsFightingForEightSpotsNeverOverbook() throws Exception {
        var sessionId = newSession();
        var tasks = new ArrayList<Callable<Booking>>();
        for (int i = 0; i < 20; i++) {
            tasks.add(() -> book.book(sessionId, UUID.randomUUID()));
        }

        var results = inParallel(tasks);

        assertThat(results).extracting(Booking::status).filteredOn(s -> s == BookingStatus.CONFIRMED).hasSize(CAPACITY);
        assertThat(results).extracting(Booking::status).filteredOn(s -> s == BookingStatus.WAITLISTED).hasSize(12);
        var stored = load(sessionId);
        assertThat(stored.confirmedCount()).isEqualTo(CAPACITY);
        assertThat(stored.waitingList()).hasSize(12);
        // Everybody got their own place in the queue: no two bookings share a position.
        assertThat(stored.bookings()).extracting(Booking::position).doesNotHaveDuplicates();
    }

    @RepeatedTest(5)
    void theSameClientClickingManyTimesGetsExactlyOneBooking() throws Exception {
        var sessionId = newSession();
        var client = UUID.randomUUID();
        var tasks = new ArrayList<Callable<Boolean>>();
        for (int i = 0; i < 6; i++) {
            tasks.add(
                    () -> {
                        try {
                            book.book(sessionId, client);
                            return true;
                        } catch (RuntimeException rejected) {
                            return false;
                        }
                    });
        }

        var results = inParallel(tasks);

        assertThat(results).filteredOn(ok -> ok).hasSize(1);
        assertThat(load(sessionId).bookings()).hasSize(1);
    }

    @RepeatedTest(3)
    void manyCancellationsAtOnceFillTheFreedSpotsFromTheQueueInOrder() throws Exception {
        var sessionId = newSession();
        var confirmed = new ArrayList<Booking>();
        for (int i = 0; i < CAPACITY; i++) {
            confirmed.add(book.book(sessionId, UUID.randomUUID()));
        }
        var waiting = new ArrayList<Booking>();
        for (int i = 0; i < 5; i++) {
            waiting.add(book.book(sessionId, UUID.randomUUID()));
        }
        var tasks = new ArrayList<Callable<Object>>();
        for (var booking : confirmed.subList(0, 3)) {
            tasks.add(() -> cancel.cancel(booking.id(), new Requester(booking.clientId(), false)));
        }

        inParallel(tasks);

        var stored = load(sessionId);
        assertThat(stored.confirmedCount()).isEqualTo(CAPACITY); // the three spots were refilled, none overbooked
        var promotedIds = stored.bookings().stream().filter(b -> b.status() == BookingStatus.CONFIRMED).map(Booking::id).toList();
        assertThat(promotedIds).containsAll(waiting.subList(0, 3).stream().map(Booking::id).toList());
        assertThat(stored.waitingList()).extracting(Booking::id).containsExactly(waiting.get(3).id(), waiting.get(4).id());
    }

    /**
     * Clients booking and an admin enrolling at once, in a session of 2 spots in a room of 8:
     * the room maximum (R9) must hold whoever gets there first.
     */
    @RepeatedTest(5)
    void adminEnrolmentsAndClientBookingsTogetherNeverExceedTheRoom() throws Exception {
        var sessionId = UUID.randomUUID();
        tx.executeWithoutResult(
                s -> sessions.save(SessionBookings.open(sessionId, UUID.randomUUID(), Instant.now().plus(Duration.ofDays(7)), 2, 8)));
        var tasks = new ArrayList<Callable<Boolean>>();
        for (int i = 0; i < 8; i++) {
            tasks.add(() -> book.book(sessionId, UUID.randomUUID()) != null);
            tasks.add(
                    () -> {
                        try {
                            retry.run(
                                    () -> {
                                        var session = sessions.findBySessionId(sessionId).orElseThrow();
                                        session.enrol(UUID.randomUUID(), Instant.now());
                                        sessions.save(session);
                                        return true;
                                    });
                            return true;
                        } catch (RuntimeException roomFull) {
                            return false;
                        }
                    });
        }

        inParallel(tasks);

        var stored = load(sessionId);
        assertThat(stored.confirmedCount()).isLessThanOrEqualTo(8).isGreaterThanOrEqualTo(2);
        assertThat(stored.bookings()).extracting(Booking::position).doesNotHaveDuplicates();
    }

    /** Raising the capacity while people queue: nobody is promoted twice, nobody skipped. */
    @RepeatedTest(3)
    void raisingTheCapacityWhileClientsBookKeepsTheQueueConsistent() throws Exception {
        var sessionId = UUID.randomUUID();
        tx.executeWithoutResult(
                s -> sessions.save(SessionBookings.open(sessionId, UUID.randomUUID(), Instant.now().plus(Duration.ofDays(7)), 2, 8)));
        var tasks = new ArrayList<Callable<Object>>();
        for (int i = 0; i < 12; i++) {
            tasks.add(() -> book.book(sessionId, UUID.randomUUID()));
        }
        tasks.add(
                () ->
                        retry.run(
                                () -> {
                                    var session = sessions.findBySessionId(sessionId).orElseThrow();
                                    session.changeCapacity(8, Instant.now(), BookingPolicy.defaults());
                                    sessions.save(session);
                                    return null;
                                }));

        inParallel(tasks);

        var stored = load(sessionId);
        assertThat(stored.confirmedCount()).isEqualTo(8);
        assertThat(stored.waitingList()).hasSize(4);
        assertThat(stored.bookings()).extracting(Booking::position).doesNotHaveDuplicates();
    }
}
