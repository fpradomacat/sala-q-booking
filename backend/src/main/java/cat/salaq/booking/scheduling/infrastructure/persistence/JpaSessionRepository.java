package cat.salaq.booking.scheduling.infrastructure.persistence;

import cat.salaq.booking.scheduling.application.SessionRepository;
import cat.salaq.booking.scheduling.domain.ActivityId;
import cat.salaq.booking.scheduling.domain.RoomId;
import cat.salaq.booking.scheduling.domain.Session;
import cat.salaq.booking.scheduling.domain.SessionId;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.Optional;
import org.springframework.stereotype.Repository;

/** Adapter: implements the {@link SessionRepository} port with JPA. */
@Repository
class JpaSessionRepository implements SessionRepository {

    private final SessionJpaRepository jpa;

    JpaSessionRepository(SessionJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public void save(Session session) {
        jpa.save(toEntity(session));
    }

    @Override
    public void saveAll(java.util.Collection<Session> sessions) {
        try {
            jpa.saveAllAndFlush(sessions.stream().map(JpaSessionRepository::toEntity).toList());
        } catch (org.springframework.dao.DataIntegrityViolationException
                | org.springframework.dao.ConcurrencyFailureException clash) {
            // Another request took the room or the instructor between our check and the insert
            // (or PostgreSQL broke a deadlock between two racing requests by aborting this one).
            throw new cat.salaq.booking.scheduling.application.SchedulingConflictException(List.of());
        }
    }

    @Override
    public List<Session> findLiveOverlapping(
            cat.salaq.booking.scheduling.domain.RoomId room, UUID instructorId, Instant from, Instant to) {
        return jpa.findOverlapping(LIVE, from, to, room.value(), instructorId)
                .stream()
                .map(JpaSessionRepository::toDomain)
                .toList();
    }

    @Override
    public List<Session> findLiveInSeriesFrom(UUID seriesId, Instant from) {
        return jpa.findBySeriesIdAndStatusInAndStartsAtGreaterThanEqualOrderByStartsAtAsc(seriesId, LIVE, from)
                .stream()
                .map(JpaSessionRepository::toDomain)
                .toList();
    }

    @Override
    public Optional<Session> findLastInSeries(UUID seriesId) {
        return jpa.findFirstBySeriesIdOrderByStartsAtDesc(seriesId).map(JpaSessionRepository::toDomain);
    }

    @Override
    public List<Session> findByStatus(cat.salaq.booking.scheduling.domain.SessionStatus status, Instant from) {
        return jpa.findByStatusAndStartsAtGreaterThanEqualOrderByStartsAtAsc(status, from).stream()
                .map(JpaSessionRepository::toDomain)
                .toList();
    }

    @Override
    public List<Session> findProposedBy(UUID instructorId, Instant from) {
        return jpa.findProposals(instructorId, from).stream().map(JpaSessionRepository::toDomain).toList();
    }

    @Override
    public List<Session> findPendingInSeries(UUID seriesId) {
        return jpa.findBySeriesIdAndStatusOrderByStartsAtAsc(
                        seriesId, cat.salaq.booking.scheduling.domain.SessionStatus.PENDING_APPROVAL)
                .stream()
                .map(JpaSessionRepository::toDomain)
                .toList();
    }

    /** Statuses that occupy the room and the instructor. */
    private static final List<cat.salaq.booking.scheduling.domain.SessionStatus> LIVE =
            List.of(
                    cat.salaq.booking.scheduling.domain.SessionStatus.SCHEDULED,
                    cat.salaq.booking.scheduling.domain.SessionStatus.PENDING_APPROVAL);

    private static SessionEntity toEntity(Session session) {
        return
                new SessionEntity(
                        session.id().value(),
                        session.activityId().value(),
                        session.roomId().value(),
                        session.instructorId(),
                        session.startsAt(),
                        (int) session.duration().toMinutes(),
                        session.capacity(),
                        session.status(),
                        session.instructions(),
                        session.endsAt(),
                        session.seriesId(),
                        session.proposedBy(),
                        session.rejectionReason());
    }

    @Override
    public Optional<Session> findById(SessionId id) {
        return jpa.findById(id.value()).map(JpaSessionRepository::toDomain);
    }

    @Override
    public List<Session> findStartingBetween(Instant from, Instant to) {
        return jpa.findByStartsAtGreaterThanEqualAndStartsAtLessThanOrderByStartsAtAsc(from, to)
                .stream()
                .map(JpaSessionRepository::toDomain)
                .toList();
    }

    @Override
    public cat.salaq.booking.scheduling.application.Paged<Session> findUpcoming(
            Instant from, UUID instructorId, java.util.Collection<ActivityId> activityIds, int page, int size) {
        var request = org.springframework.data.domain.PageRequest.of(page, size, org.springframework.data.domain.Sort.by("startsAt"));
        var scheduled = cat.salaq.booking.scheduling.domain.SessionStatus.SCHEDULED;
        var ids = activityIds == null ? null : activityIds.stream().map(ActivityId::value).toList();
        var found =
                ids == null
                        ? (instructorId == null
                                ? jpa.findByStatusAndStartsAtGreaterThanEqual(scheduled, from, request)
                                : jpa.findByStatusAndInstructorIdAndStartsAtGreaterThanEqual(scheduled, instructorId, from, request))
                        : (instructorId == null
                                ? jpa.findByStatusAndActivityIdInAndStartsAtGreaterThanEqual(scheduled, ids, from, request)
                                : jpa.findByStatusAndInstructorIdAndActivityIdInAndStartsAtGreaterThanEqual(
                                        scheduled, instructorId, ids, from, request));
        return new cat.salaq.booking.scheduling.application.Paged<>(
                found.getContent().stream().map(JpaSessionRepository::toDomain).toList(), page, size, found.getTotalElements());
    }

    @Override
    public boolean existsForActivity(ActivityId activityId) {
        return jpa.existsByActivityId(activityId.value());
    }

    private static Session toDomain(SessionEntity e) {
        return new Session(
                new SessionId(e.getId()),
                new ActivityId(e.getActivityId()),
                new RoomId(e.getRoomId()),
                e.getInstructorId(),
                e.getStartsAt(),
                Duration.ofMinutes(e.getDurationMinutes()),
                e.getCapacity(),
                e.getStatus(),
                e.getInstructions(),
                e.getSeriesId(),
                e.getProposedBy(),
                e.getRejectionReason());
    }
}
