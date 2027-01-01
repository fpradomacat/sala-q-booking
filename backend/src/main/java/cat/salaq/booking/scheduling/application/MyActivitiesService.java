package cat.salaq.booking.scheduling.application;

import cat.salaq.booking.scheduling.domain.Activity;
import cat.salaq.booking.scheduling.domain.ActivityId;
import cat.salaq.booking.scheduling.domain.Room;
import cat.salaq.booking.scheduling.domain.RuleViolationException;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Use cases: an instructor keeps their own activities (name, description, usual duration and
 * capacity). There is no shared catalogue and nobody else edits them. Sessions already scheduled
 * keep the duration and capacity they were created with.
 */
@Service
public class MyActivitiesService {

    private final ActivityRepository activities;
    private final RoomRepository rooms;
    private final SessionRepository sessions;

    public MyActivitiesService(ActivityRepository activities, RoomRepository rooms, SessionRepository sessions) {
        this.activities = activities;
        this.rooms = rooms;
        this.sessions = sessions;
    }

    @Transactional(readOnly = true)
    public List<Activity> of(Requester requester) {
        requireInstructor(requester);
        return activities.findByOwner(requester.userId());
    }

    @Transactional
    public ActivityId create(Requester requester, CreateActivityCommand command) {
        requireInstructor(requester);
        var activity = build(ActivityId.newId(), requester.userId(), command);
        activities.save(activity);
        return activity.id();
    }

    @Transactional
    public void update(Requester requester, ActivityId id, CreateActivityCommand command) {
        requireOwned(requester, id);
        activities.save(build(id, requester.userId(), command));
    }

    /** Only an activity nobody has ever scheduled can go: history is never rewritten. */
    @Transactional
    public void delete(Requester requester, ActivityId id) {
        requireOwned(requester, id);
        if (sessions.existsForActivity(id)) {
            throw new RuleViolationException("The activity has sessions and cannot be deleted");
        }
        activities.delete(id);
    }

    private Activity build(ActivityId id, UUID ownerId, CreateActivityCommand command) {
        int largestRoom = rooms.findAll().stream().mapToInt(Room::maxCapacity).max().orElse(0);
        if (command.defaultCapacity() > largestRoom) {
            throw new RuleViolationException(
                    "Default capacity %d exceeds the largest room (%d)".formatted(command.defaultCapacity(), largestRoom));
        }
        return new Activity(
                id,
                ownerId,
                command.name(),
                command.description() == null ? "" : command.description(),
                command.defaultCapacity(),
                Duration.ofMinutes(command.durationMinutes()));
    }

    private void requireOwned(Requester requester, ActivityId id) {
        requireInstructor(requester);
        var activity = activities.findById(id).orElseThrow(() -> new NotFoundException("Unknown activity"));
        if (!activity.ownerId().equals(requester.userId())) {
            throw new ForbiddenException("Only the instructor who created the activity can change it");
        }
    }

    private static void requireInstructor(Requester requester) {
        if (!requester.instructor()) {
            throw new ForbiddenException("Only instructors have activities");
        }
    }
}
