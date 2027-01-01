package cat.salaq.booking.scheduling.application;

import cat.salaq.booking.media.ImageNormalizer;
import cat.salaq.booking.media.UploadLimiter;
import cat.salaq.booking.scheduling.domain.ActivityId;
import java.time.Clock;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Use case: the banner picture of an activity. Only the instructor who owns the activity sets or
 * removes it; it is public, like the activity itself.
 */
@Service
public class ActivityPhotoService {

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
    public void replace(ActivityId activityId, byte[] raw, Requester requester) {
        requireOwner(activityId, requester);
        limiter.checkAllowed(requester.userId());
        var picture = ImageNormalizer.banner(raw);
        photos.save(activityId, picture.bytes(), picture.contentType(), clock.instant());
    }

    @Transactional
    public void remove(ActivityId activityId, Requester requester) {
        requireOwner(activityId, requester);
        photos.delete(activityId);
    }

    @Transactional(readOnly = true)
    public Optional<ActivityPhotos.Stored> view(ActivityId activityId) {
        return photos.find(activityId);
    }

    /** The picture version of each activity that has one, to build image addresses. */
    @Transactional(readOnly = true)
    public Map<ActivityId, Long> versions(Collection<ActivityId> activityIds) {
        return photos.versionsOf(activityIds);
    }

    private void requireOwner(ActivityId activityId, Requester requester) {
        var activity = activities.findById(activityId).orElseThrow(() -> new NotFoundException("Activity not found"));
        if (!requester.instructor() || !activity.ownerId().equals(requester.userId())) {
            throw new ForbiddenException("Only the instructor who owns the activity can change its picture");
        }
    }
}
