package cat.salaq.booking.identity.application;

import cat.salaq.booking.identity.domain.UserId;
import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Port: where profile photos are kept. */
public interface UserPhotos {

    /** A stored photo; {@code version} changes every time it is replaced. */
    record Stored(byte[] bytes, String contentType, long version) {}

    void save(UserId userId, byte[] bytes, String contentType, Instant now);

    Optional<Stored> find(UserId userId);

    void delete(UserId userId);

    /** The version of the photo of each of these users who has one. */
    Map<UUID, Long> versions(Collection<UUID> userIds);
}
