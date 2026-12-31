package cat.salaq.booking.scheduling.application;

import cat.salaq.booking.scheduling.domain.Room;
import cat.salaq.booking.scheduling.domain.RoomId;
import java.util.List;
import java.util.Optional;

/** Port: how the application finds rooms. */
public interface RoomRepository {

    Optional<Room> findById(RoomId id);

    List<Room> findAll();
}
