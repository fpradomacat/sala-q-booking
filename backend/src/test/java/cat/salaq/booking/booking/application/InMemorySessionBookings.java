package cat.salaq.booking.booking.application;

import cat.salaq.booking.booking.domain.Booking;
import cat.salaq.booking.booking.domain.BookingId;
import cat.salaq.booking.booking.domain.SessionBookings;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Fake of the repository port; can be told to fail with a concurrent-update conflict. */
class InMemorySessionBookings implements SessionBookingsRepository {

    final Map<UUID, SessionBookings> stored = new HashMap<>();
    int conflictsToThrow = 0;
    int saveCalls = 0;

    @Override
    public Optional<SessionBookings> findBySessionId(UUID sessionId) {
        return Optional.ofNullable(stored.get(sessionId)).map(InMemorySessionBookings::copy);
    }

    @Override
    public Optional<SessionBookings> inspect(UUID sessionId) {
        return findBySessionId(sessionId);
    }

    @Override
    public Optional<SessionBookings> findByBookingId(BookingId bookingId) {
        return stored.values().stream()
                .filter(s -> s.bookings().stream().anyMatch(b -> b.id().equals(bookingId)))
                .findFirst()
                .map(InMemorySessionBookings::copy);
    }

    @Override
    public void save(SessionBookings session) {
        saveCalls++;
        if (conflictsToThrow > 0) {
            conflictsToThrow--;
            throw new ConcurrentBookingUpdateException(new RuntimeException("simulated"));
        }
        stored.put(session.sessionId(), copy(session));
    }

    @Override
    public List<SessionAvailability> findAvailability(java.time.Instant from, java.time.Instant to) {
        return stored.values().stream()
                .filter(s -> !s.startsAt().isBefore(from) && s.startsAt().isBefore(to))
                .map(s -> new SessionAvailability(s.sessionId(), (int) s.confirmedCount(), s.waitingList().size()))
                .toList();
    }

    @Override
    public List<MyBooking> findByClient(UUID clientId) {
        var result = new ArrayList<MyBooking>();
        stored.values().forEach(s -> s.bookings().stream()
                .filter(b -> b.clientId().equals(clientId))
                .forEach(b -> result.add(new MyBooking(b.id().value(), s.sessionId(), s.startsAt(), b.status()))));
        return result;
    }

    /** Like a database, loading gives a separate copy so unsaved changes are not visible. */
    private static SessionBookings copy(SessionBookings s) {
        List<Booking> bookings = s.bookings();
        return SessionBookings.restore(
                s.sessionId(), s.instructorId(), s.startsAt(), s.capacity(), s.roomMaxCapacity(), s.isCancelled(), bookings);
    }
}
