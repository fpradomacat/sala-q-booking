package cat.salaq.booking.scheduling.infrastructure.persistence;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import cat.salaq.booking.scheduling.domain.SessionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface SessionJpaRepository extends JpaRepository<SessionEntity, UUID> {

    List<SessionEntity> findByStartsAtGreaterThanEqualAndStartsAtLessThanOrderByStartsAtAsc(
            Instant from, Instant to);

    boolean existsByActivityId(UUID activityId);

    /** Live sessions overlapping {@code [from, to)} that use the room or are led by the instructor. */
    @Query(
            """
            select s from SessionEntity s
            where s.status = :status and s.startsAt < :to and s.endsAt > :from
              and (s.roomId = :room or s.instructorId = :instructor)
            order by s.startsAt
            """)
    List<SessionEntity> findOverlapping(
            @Param("status") SessionStatus status,
            @Param("from") Instant from,
            @Param("to") Instant to,
            @Param("room") UUID room,
            @Param("instructor") UUID instructor);

    List<SessionEntity> findBySeriesIdAndStatusAndStartsAtGreaterThanEqualOrderByStartsAtAsc(
            UUID seriesId, SessionStatus status, Instant from);
}
