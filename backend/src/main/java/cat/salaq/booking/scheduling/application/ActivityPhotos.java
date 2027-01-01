package cat.salaq.booking.scheduling.application;

import cat.salaq.booking.scheduling.domain.ActivityId;
import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;

/** Port: where activity pictures are kept (one per activity). */
public interface ActivityPhotos {

    record Stored(byte[] bytes, String contentType, long version) {}

    void save(ActivityId activityId, byte[] bytes, String contentType, Instant now);

    Optional<Stored> find(ActivityId activityId);

    void delete(ActivityId activityId);

    /** The version of the picture of each of these activities that has one (bytes left out). */
    Map<ActivityId, Long> versionsOf(Collection<ActivityId> activityIds);
}
