package cat.salaq.booking.identity.application;

import cat.salaq.booking.identity.domain.Role;
import cat.salaq.booking.media.ImageNormalizer;
import cat.salaq.booking.media.UploadLimiter;
import cat.salaq.booking.identity.domain.UserId;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Use case: a person's optional profile photo. Instructors' and administrators' photos are public
 * (they appear on the class page); a client's is seen only by that person and by staff.
 */
@Service
public class ProfilePhotoService {

    private final UserPhotos photos;
    private final UserRepository users;
    private final UploadLimiter limiter;
    private final Clock clock;

    public ProfilePhotoService(UserPhotos photos, UserRepository users, UploadLimiter limiter, Clock clock) {
        this.photos = photos;
        this.users = users;
        this.limiter = limiter;
        this.clock = clock;
    }

    /** Who is looking: nobody (anonymous) or a signed-in person with a role. */
    public record Viewer(UUID id, Role role) {}

    @Transactional
    public long replace(UserId userId, byte[] raw) {
        limiter.checkAllowed(userId.value());
        var photo = ImageNormalizer.avatar(raw);
        photos.save(userId, photo.bytes(), photo.contentType(), clock.instant());
        return photos.find(userId).orElseThrow().version();
    }

    @Transactional
    public void remove(UserId userId) {
        photos.delete(userId);
    }

    /** The photo if it exists and the viewer may see it; otherwise nothing (no hint which). */
    @Transactional(readOnly = true)
    public Optional<UserPhotos.Stored> view(UserId ownerId, Optional<Viewer> viewer) {
        var owner = users.findById(ownerId);
        if (owner.isEmpty()) {
            return Optional.empty();
        }
        boolean publicPhoto = owner.get().role() != Role.CLIENT;
        boolean allowed =
                publicPhoto
                        || viewer.filter(v -> v.id().equals(ownerId.value()) || v.role() != Role.CLIENT).isPresent();
        return allowed ? photos.find(ownerId) : Optional.empty();
    }

    /** Whether the photo is the same for everybody, so that shared caches may keep it. */
    @Transactional(readOnly = true)
    public boolean isPublic(UserId ownerId) {
        return users.findById(ownerId).map(u -> u.role() != Role.CLIENT).orElse(false);
    }
}
