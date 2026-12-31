package cat.salaq.booking.booking.infrastructure.persistence;

import jakarta.persistence.LockModeType;
import java.time.Instant;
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

    /** One row per session: id, confirmed count, waiting count. */
    @Query(
            """
            select s.sessionId,
                   coalesce(sum(case when b.status = cat.salaq.booking.booking.domain.BookingStatus.CONFIRMED then 1 else 0 end), 0),
                   coalesce(sum(case when b.status = cat.salaq.booking.booking.domain.BookingStatus.WAITLISTED then 1 else 0 end), 0)
            from SessionBookingsEntity s left join s.bookings b
            where s.startsAt >= :from and s.startsAt < :to
            group by s.sessionId
            """)
    List<Object[]> countBookings(Instant from, Instant to);

    @Query("select b from BookingEntity b join fetch b.session where b.clientId = :clientId order by b.session.startsAt desc")
    List<BookingEntity> findByClient(UUID clientId);
}
