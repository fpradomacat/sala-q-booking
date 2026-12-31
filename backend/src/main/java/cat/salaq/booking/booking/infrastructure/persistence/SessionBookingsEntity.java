package cat.salaq.booking.booking.infrastructure.persistence;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "session_bookings")
class SessionBookingsEntity {

    @Id
    @Column(name = "session_id")
    private UUID sessionId;

    @Column(name = "instructor_id", nullable = false)
    private UUID instructorId;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    @Column(name = "room_max_capacity", nullable = false)
    private int roomMaxCapacity;

    @Column(nullable = false)
    private int capacity;

    @Column(nullable = false)
    private boolean cancelled;

    @Version private long version;

    @OneToMany(mappedBy = "session", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position")
    private List<BookingEntity> bookings = new ArrayList<>();

    protected SessionBookingsEntity() {}

    SessionBookingsEntity(
            UUID sessionId, UUID instructorId, Instant startsAt, int capacity, int roomMaxCapacity, boolean cancelled) {
        this.sessionId = sessionId;
        this.instructorId = instructorId;
        this.startsAt = startsAt;
        this.roomMaxCapacity = roomMaxCapacity;
        this.capacity = capacity;
        this.cancelled = cancelled;
    }

    UUID getSessionId() {
        return sessionId;
    }

    Instant getStartsAt() {
        return startsAt;
    }

    int getCapacity() {
        return capacity;
    }

    void setCapacity(int capacity) {
        this.capacity = capacity;
    }

    UUID getInstructorId() {
        return instructorId;
    }

    int getRoomMaxCapacity() {
        return roomMaxCapacity;
    }

    boolean isCancelled() {
        return cancelled;
    }

    void setCancelled(boolean cancelled) {
        this.cancelled = cancelled;
    }

    List<BookingEntity> getBookings() {
        return bookings;
    }
}
