package cat.salaq.booking.scheduling.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "activity")
class ActivityEntity {

    @Id private UUID id;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String description;

    @Column(name = "default_capacity", nullable = false)
    private int defaultCapacity;

    @Column(name = "duration_minutes", nullable = false)
    private int durationMinutes;

    protected ActivityEntity() {}

    ActivityEntity(
            UUID id, UUID ownerId, String name, String description, int defaultCapacity, int durationMinutes) {
        this.id = id;
        this.ownerId = ownerId;
        this.name = name;
        this.description = description;
        this.defaultCapacity = defaultCapacity;
        this.durationMinutes = durationMinutes;
    }

    UUID getId() {
        return id;
    }

    UUID getOwnerId() {
        return ownerId;
    }

    String getName() {
        return name;
    }

    String getDescription() {
        return description;
    }

    int getDefaultCapacity() {
        return defaultCapacity;
    }

    int getDurationMinutes() {
        return durationMinutes;
    }
}
