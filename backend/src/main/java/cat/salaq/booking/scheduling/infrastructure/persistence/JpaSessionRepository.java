package cat.salaq.booking.scheduling.infrastructure.persistence;

import cat.salaq.booking.scheduling.application.SessionRepository;
import cat.salaq.booking.scheduling.domain.ActivityId;
import cat.salaq.booking.scheduling.domain.RoomId;
import cat.salaq.booking.scheduling.domain.Session;
import cat.salaq.booking.scheduling.domain.SessionId;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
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
        jpa.save(
                new SessionEntity(
                        session.id().value(),
                        session.activityId().value(),
                        session.roomId().value(),
                        session.instructorId(),
                        session.startsAt(),
                        (int) session.duration().toMinutes(),
                        session.capacity(),
                        session.status(),
                        session.instructions()));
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
                e.getInstructions());
    }
}
