package cat.salaq.booking.scheduling.application;

import cat.salaq.booking.scheduling.domain.Activity;
import cat.salaq.booking.scheduling.domain.Room;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Use case: what an admin can choose from when scheduling a session. */
@Service
@Transactional(readOnly = true)
public class ListCatalogService {

    private final ActivityRepository activities;
    private final RoomRepository rooms;

    public ListCatalogService(ActivityRepository activities, RoomRepository rooms) {
        this.activities = activities;
        this.rooms = rooms;
    }

    public List<Activity> activities() {
        return activities.findAll();
    }

    public List<Room> rooms() {
        return rooms.findAll();
    }
}
