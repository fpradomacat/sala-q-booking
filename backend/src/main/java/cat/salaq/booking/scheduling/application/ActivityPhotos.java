package cat.salaq.booking.scheduling.application;

import cat.salaq.booking.scheduling.domain.ActivityId;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Port: where activity pictures are kept. */
public interface ActivityPhotos {

    /** The owner of the photo every instructor falls back to, set by an administrator. */
    UUID DEFAULT_OWNER = new UUID(0, 0);

    record Stored(byte[] bytes, String contentType, long version) {}

    /** One stored photo, without its bytes. */
    record Entry(ActivityId activityId, UUID ownerId, long version) {}

    void save(ActivityId activityId, UUID ownerId, byte[] bytes, String contentType, Instant now);

    Optional<Stored> find(ActivityId activityId, UUID ownerId);

    void delete(ActivityId activityId, UUID ownerId);

    /** Every photo of these activities (bytes left out). */
    List<Entry> entriesOf(Collection<ActivityId> activityIds);

    /** The photos set by this owner, or the default ones for {@link #DEFAULT_OWNER}. */
    List<Entry> entriesOwnedBy(UUID ownerId);
}
