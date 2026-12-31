package cat.salaq.booking.scheduling.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "room")
class RoomEntity {

    @Id private UUID id;

    @Column(nullable = false)
    private String name;

    @Column(name = "max_capacity", nullable = false)
    private int maxCapacity;

    protected RoomEntity() {}

    RoomEntity(UUID id, String name, int maxCapacity) {
        this.id = id;
        this.name = name;
        this.maxCapacity = maxCapacity;
    }

    UUID getId() {
        return id;
    }

    String getName() {
        return name;
    }

    int getMaxCapacity() {
        return maxCapacity;
    }
}
