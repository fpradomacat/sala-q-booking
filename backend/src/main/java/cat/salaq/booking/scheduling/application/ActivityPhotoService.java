package cat.salaq.booking.scheduling.application;

import cat.salaq.booking.media.ImageNormalizer;
import cat.salaq.booking.media.UploadLimiter;
import cat.salaq.booking.scheduling.domain.ActivityId;
import java.time.Clock;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Use case: the banner picture of an activity. Each instructor may set their own for every
 * activity (shown on the sessions they lead), and an administrator a default that covers the
 * instructors who set none. Pictures are public.
 */
@Service
public class ActivityPhotoService {

    /** Whose picture a change is about. */
    public enum Scope {
        ME,
        DEFAULT
    }

    private final ActivityPhotos photos;
    private final ActivityRepository activities;
    private final UploadLimiter limiter;
    private final Clock clock;

    public ActivityPhotoService(ActivityPhotos photos, ActivityRepository activities, UploadLimiter limiter, Clock clock) {
        this.photos = photos;
        this.activities = activities;
        this.limiter = limiter;
        this.clock = clock;
    }

    @Transactional
    public void replace(ActivityId activityId, Scope scope, byte[] raw, Requester requester) {
        var owner = ownerFor(scope, requester);
        requireActivity(activityId);
        limiter.checkAllowed(requester.userId());
        var picture = ImageNormalizer.banner(raw);
        photos.save(activityId, owner, picture.bytes(), picture.contentType(), clock.instant());
    }

    @Transactional
    public void remove(ActivityId activityId, Scope scope, Requester requester) {
        photos.delete(activityId, ownerFor(scope, requester));
    }

    /** The picture shown for a session led by {@code instructorId}: theirs, else the default. */
    @Transactional(readOnly = true)
    public Optional<ActivityPhotos.Stored> view(ActivityId activityId, UUID instructorId) {
        var own = instructorId == null ? Optional.<ActivityPhotos.Stored>empty() : photos.find(activityId, instructorId);
        return own.or(() -> photos.find(activityId, ActivityPhotos.DEFAULT_OWNER));
    }

    /** What the person has set, plus the defaults (so that an administrator sees both). */
    @Transactional(readOnly = true)
    public List<ActivityPhotos.Entry> mineAndDefaults(Requester requester) {
        var result = new java.util.ArrayList<>(photos.entriesOwnedBy(requester.userId()));
        result.addAll(photos.entriesOwnedBy(ActivityPhotos.DEFAULT_OWNER));
        return result;
    }

    /**
     * For each (activity, instructor) pair, the version of the picture that would be shown, left out
     * when there is none. Used to build the image address of a session.
     */
    @Transactional(readOnly = true)
    public Map<Key, Long> versions(Collection<Key> pairs) {
        var activityIds = pairs.stream().map(Key::activityId).distinct().toList();
        var byOwner = new HashMap<Key, Long>();
        for (var entry : photos.entriesOf(activityIds)) {
            byOwner.put(new Key(entry.activityId(), entry.ownerId()), entry.version());
        }
        var result = new HashMap<Key, Long>();
        for (var pair : pairs) {
            var version = byOwner.getOrDefault(pair, byOwner.get(new Key(pair.activityId(), ActivityPhotos.DEFAULT_OWNER)));
            if (version != null) {
                result.put(pair, version);
            }
        }
        return result;
    }

    /** An activity seen with the instructor leading it (or the default owner). */
    public record Key(ActivityId activityId, UUID ownerId) {}

    private static UUID ownerFor(Scope scope, Requester requester) {
        if (scope == Scope.DEFAULT) {
            if (!requester.admin()) {
                throw new ForbiddenException("Only an administrator can set the default picture");
            }
            return ActivityPhotos.DEFAULT_OWNER;
        }
        if (!requester.admin() && !requester.instructor()) {
            throw new ForbiddenException("Only instructors and administrators can set activity pictures");
        }
        return requester.userId();
    }

    private void requireActivity(ActivityId id) {
        if (activities.findById(id).isEmpty()) {
            throw new NotFoundException("Activity not found");
        }
    }
}
