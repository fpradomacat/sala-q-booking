package cat.salaq.booking.booking.infrastructure.persistence;

import cat.salaq.booking.booking.application.ConcurrentBookingUpdateException;
import cat.salaq.booking.booking.application.MyBooking;
import cat.salaq.booking.booking.application.SessionAvailability;
import cat.salaq.booking.booking.application.SessionBookingsRepository;
import cat.salaq.booking.booking.domain.Booking;
import cat.salaq.booking.booking.domain.BookingId;
import cat.salaq.booking.booking.domain.SessionBookings;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Repository;

/**
 * Adapter between the aggregate and its JPA entities. Entities are kept apart from the
 * domain on purpose, so the domain stays free of framework code.
 */
@Repository
class JpaSessionBookingsRepository implements SessionBookingsRepository {

    private final SessionBookingsJpaRepository jpa;

    JpaSessionBookingsRepository(SessionBookingsJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Optional<SessionBookings> findBySessionId(UUID sessionId) {
        return jpa.findForUpdate(sessionId).map(JpaSessionBookingsRepository::toDomain);
    }

    @Override
    public Optional<SessionBookings> inspect(UUID sessionId) {
        return jpa.findById(sessionId).map(JpaSessionBookingsRepository::toDomain);
    }

    @Override
    public Optional<SessionBookings> findByBookingId(BookingId bookingId) {
        return jpa.findForUpdateByBookingId(bookingId.value()).map(JpaSessionBookingsRepository::toDomain);
    }

    @Override
    public void save(SessionBookings session) {
        var entity =
                jpa.findById(session.sessionId())
                        .orElseGet(
                                () ->
                                        new SessionBookingsEntity(
                                                session.sessionId(),
                                                session.instructorId(),
                                                session.startsAt(),
                                                session.capacity(),
                                                session.roomMaxCapacity(),
                                                session.isCancelled()));
        entity.setCancelled(session.isCancelled());
        entity.setCapacity(session.capacity());

        var existing = new HashMap<UUID, BookingEntity>();
        entity.getBookings().forEach(b -> existing.put(b.getId(), b));
        for (Booking booking : session.bookings()) {
            var current = existing.get(booking.id().value());
            if (current == null) {
                entity.getBookings()
                        .add(
                                new BookingEntity(
                                        booking.id().value(), entity, booking.clientId(), booking.status(), booking.position(), booking.requestedAt()));
            } else {
                current.setStatus(booking.status());
            }
        }
        try {
            jpa.saveAndFlush(entity);
        } catch (ObjectOptimisticLockingFailureException conflict) {
            throw new ConcurrentBookingUpdateException(conflict);
        } catch (DataIntegrityViolationException conflict) {
            // Two requests inserted at the same moment (same position or same client): the
            // retry reloads the session and the domain rules give the proper answer.
            throw new ConcurrentBookingUpdateException(conflict);
        }
    }

    @Override
    public List<SessionAvailability> findAvailability(Instant from, Instant to) {
        return jpa.countBookings(from, to).stream()
                .map(row -> new SessionAvailability((UUID) row[0], ((Number) row[1]).intValue(), ((Number) row[2]).intValue()))
                .toList();
    }

    @Override
    public List<MyBooking> findByClient(UUID clientId) {
        return jpa.findByClient(clientId).stream()
                .map(b -> new MyBooking(b.getId(), b.getSession().getSessionId(), b.getSession().getStartsAt(), b.getStatus()))
                .toList();
    }

    private static SessionBookings toDomain(SessionBookingsEntity entity) {
        var bookings =
                entity.getBookings().stream()
                        .map(b -> new Booking(new BookingId(b.getId()), b.getClientId(), b.getStatus(), b.getPosition(), b.getRequestedAt()))
                        .toList();
        return SessionBookings.restore(
                entity.getSessionId(),
                entity.getInstructorId(),
                entity.getStartsAt(),
                entity.getCapacity(),
                entity.getRoomMaxCapacity(),
                entity.isCancelled(),
                bookings);
    }
}
