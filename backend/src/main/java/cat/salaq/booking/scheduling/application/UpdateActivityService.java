package cat.salaq.booking.scheduling.application;

import cat.salaq.booking.scheduling.domain.Activity;
import cat.salaq.booking.scheduling.domain.ActivityId;
import cat.salaq.booking.scheduling.domain.Room;
import cat.salaq.booking.scheduling.domain.RuleViolationException;
import java.time.Duration;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Use case: correct an activity in the catalogue. Sessions already scheduled keep the duration
 * and capacity they were created with; only new sessions use the new values.
 */
@Service
public class UpdateActivityService {

    private final ActivityRepository activities;
    private final RoomRepository rooms;

    public UpdateActivityService(ActivityRepository activities, RoomRepository rooms) {
        this.activities = activities;
        this.rooms = rooms;
    }

    @Transactional
    public void update(ActivityId id, CreateActivityCommand command) {
        activities.findById(id).orElseThrow(() -> new NotFoundException("Unknown activity"));
        int largestRoom = rooms.findAll().stream().mapToInt(Room::maxCapacity).max().orElse(0);
        if (command.defaultCapacity() > largestRoom) {
            throw new RuleViolationException(
                    "Default capacity %d exceeds the largest room (%d)".formatted(command.defaultCapacity(), largestRoom));
        }
        activities.save(
                new Activity(
                        id,
                        command.name(),
                        command.description() == null ? "" : command.description(),
                        command.defaultCapacity(),
                        Duration.ofMinutes(command.durationMinutes())));
    }
}
