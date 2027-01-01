package cat.salaq.booking.scheduling.infrastructure.persistence;

import cat.salaq.booking.scheduling.application.ActivityRepository;
import cat.salaq.booking.scheduling.domain.Activity;
import cat.salaq.booking.scheduling.domain.ActivityId;
import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

/** Adapter: implements the {@link ActivityRepository} port with JPA. */
@Repository
class JpaActivityRepository implements ActivityRepository {

    private final ActivityJpaRepository jpa;

    JpaActivityRepository(ActivityJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public void save(Activity activity) {
        jpa.save(
                new ActivityEntity(
                        activity.id().value(),
                        activity.ownerId(),
                        activity.name(),
                        activity.description(),
                        activity.defaultCapacity(),
                        (int) activity.duration().toMinutes()));
    }

    @Override
    public void delete(ActivityId id) {
        jpa.deleteById(id.value());
    }

    @Override
    public Optional<Activity> findById(ActivityId id) {
        return jpa.findById(id.value()).map(JpaActivityRepository::toDomain);
    }

    @Override
    public List<Activity> findAllById(Collection<ActivityId> ids) {
        return jpa.findAllById(ids.stream().map(ActivityId::value).toList()).stream()
                .map(JpaActivityRepository::toDomain)
                .toList();
    }

    @Override
    public List<Activity> findByOwner(UUID ownerId) {
        return jpa.findByOwnerIdOrderByName(ownerId).stream().map(JpaActivityRepository::toDomain).toList();
    }

    @Override
    public List<Activity> findAll() {
        return jpa.findAll(Sort.by("name")).stream().map(JpaActivityRepository::toDomain).toList();
    }

    private static Activity toDomain(ActivityEntity e) {
        return new Activity(
                new ActivityId(e.getId()),
                e.getOwnerId(),
                e.getName(),
                e.getDescription(),
                e.getDefaultCapacity(),
                Duration.ofMinutes(e.getDurationMinutes()));
    }
}
