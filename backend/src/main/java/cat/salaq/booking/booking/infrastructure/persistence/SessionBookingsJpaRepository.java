package cat.salaq.booking.booking.infrastructure.persistence;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

interface SessionBookingsJpaRepository extends JpaRepository<SessionBookingsEntity, UUID> {

    /**
     * Loads for modification. OPTIMISTIC_FORCE_INCREMENT bumps the version on every
     * commit, even when only the child bookings changed, so two transactions that change
     * the same session can never both succeed.
     */
    @Lock(LockModeType.OPTIMISTIC_FORCE_INCREMENT)
    @Query("select s from SessionBookingsEntity s where s.sessionId = :sessionId")
    Optional<SessionBookingsEntity> findForUpdate(UUID sessionId);

    @Lock(LockModeType.OPTIMISTIC_FORCE_INCREMENT)
    @Query("select s from SessionBookingsEntity s join s.bookings b where b.id = :bookingId")
    Optional<SessionBookingsEntity> findForUpdateByBookingId(UUID bookingId);

    @Query("select b from BookingEntity b join fetch b.session where b.clientId = :clientId order by b.session.startsAt desc")
    List<BookingEntity> findByClient(UUID clientId);
}
