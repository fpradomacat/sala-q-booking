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
            where s.status in :status and s.startsAt < :to and s.endsAt > :from
              and (s.roomId = :room or s.instructorId = :instructor)
            order by s.startsAt
            """)
    List<SessionEntity> findOverlapping(
            @Param("status") List<SessionStatus> status,
            @Param("from") Instant from,
            @Param("to") Instant to,
            @Param("room") UUID room,
            @Param("instructor") UUID instructor);

    List<SessionEntity> findBySeriesIdAndStatusInAndStartsAtGreaterThanEqualOrderByStartsAtAsc(
            UUID seriesId, List<SessionStatus> status, Instant from);

    List<SessionEntity> findBySeriesIdAndStatusOrderByStartsAtAsc(UUID seriesId, SessionStatus status);

    List<SessionEntity> findByStatusAndStartsAtGreaterThanEqualOrderByStartsAtAsc(SessionStatus status, Instant from);

    org.springframework.data.domain.Page<SessionEntity> findByStatusAndStartsAtGreaterThanEqual(
            SessionStatus status, Instant from, org.springframework.data.domain.Pageable page);

    org.springframework.data.domain.Page<SessionEntity> findByStatusAndActivityIdInAndStartsAtGreaterThanEqual(
            SessionStatus status,
            java.util.Collection<UUID> activityIds,
            Instant from,
            org.springframework.data.domain.Pageable page);

    org.springframework.data.domain.Page<SessionEntity> findByStatusAndInstructorIdAndActivityIdInAndStartsAtGreaterThanEqual(
            SessionStatus status,
            UUID instructorId,
            java.util.Collection<UUID> activityIds,
            Instant from,
            org.springframework.data.domain.Pageable page);

    org.springframework.data.domain.Page<SessionEntity> findByStatusAndInstructorIdAndStartsAtGreaterThanEqual(
            SessionStatus status, UUID instructorId, Instant from, org.springframework.data.domain.Pageable page);

    /** What an instructor proposed and has not seen approved: still pending, or turned down. */
    @Query(
            """
            select s from SessionEntity s
            where s.proposedBy = :instructor and s.startsAt >= :from
              and s.status in (cat.salaq.booking.scheduling.domain.SessionStatus.PENDING_APPROVAL,
                               cat.salaq.booking.scheduling.domain.SessionStatus.REJECTED)
            order by s.startsAt
            """)
    List<SessionEntity> findProposals(@Param("instructor") UUID instructor, @Param("from") Instant from);

    java.util.Optional<SessionEntity> findFirstBySeriesIdOrderByStartsAtDesc(java.util.UUID seriesId);
}
