package cat.salaq.booking.scheduling.infrastructure.persistence;

import cat.salaq.booking.scheduling.application.RoomRepository;
import cat.salaq.booking.scheduling.domain.Room;
import cat.salaq.booking.scheduling.domain.RoomId;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

/** Adapter: implements the {@link RoomRepository} port with JPA. */
@Repository
class JpaRoomRepository implements RoomRepository {

    private final RoomJpaRepository jpa;

    JpaRoomRepository(RoomJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public List<Room> findAll() {
        return jpa.findAll().stream().map(JpaRoomRepository::toDomain).toList();
    }

    @Override
    public Optional<Room> findById(RoomId id) {
        return jpa.findById(id.value()).map(JpaRoomRepository::toDomain);
    }

    private static Room toDomain(RoomEntity e) {
        return new Room(new RoomId(e.getId()), e.getName(), e.getMaxCapacity());
    }
}
