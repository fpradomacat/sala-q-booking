package cat.salaq.booking.scheduling.application;

import cat.salaq.booking.scheduling.domain.Activity;
import cat.salaq.booking.scheduling.domain.ActivityId;
import cat.salaq.booking.scheduling.domain.Room;
import cat.salaq.booking.scheduling.domain.RuleViolationException;
import java.time.Duration;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Use case: add a new kind of class to the catalogue. */
@Service
public class CreateActivityService {

    private final ActivityRepository activities;
    private final RoomRepository rooms;

    public CreateActivityService(ActivityRepository activities, RoomRepository rooms) {
        this.activities = activities;
        this.rooms = rooms;
    }

    @Transactional
    public ActivityId create(CreateActivityCommand command) {
        int largestRoom = rooms.findAll().stream().mapToInt(Room::maxCapacity).max().orElse(0);
        if (command.defaultCapacity() > largestRoom) {
            throw new RuleViolationException(
                    "Default capacity %d exceeds the largest room (%d)".formatted(command.defaultCapacity(), largestRoom));
        }
        var activity =
                new Activity(
                        ActivityId.newId(),
                        command.name(),
                        command.description() == null ? "" : command.description(),
                        command.defaultCapacity(),
                        Duration.ofMinutes(command.durationMinutes()));
        activities.save(activity);
        return activity.id();
    }
}
