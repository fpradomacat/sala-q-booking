package cat.salaq.booking.scheduling.application;

import cat.salaq.booking.scheduling.domain.Activity;
import cat.salaq.booking.scheduling.domain.ActivityId;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Port: how the application stores and finds activities. */
public interface ActivityRepository {

    void save(Activity activity);

    void delete(ActivityId id);

    Optional<Activity> findById(ActivityId id);

    List<Activity> findAllById(Collection<ActivityId> ids);

    /** The activities of one instructor, by name. */
    List<Activity> findByOwner(UUID ownerId);

    /** All activities ordered by name. */
    List<Activity> findAll();
}
