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

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    @Column(nullable = false)
    private int capacity;

    @Column(nullable = false)
    private boolean cancelled;

    @Version private long version;

    @OneToMany(mappedBy = "session", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position")
    private List<BookingEntity> bookings = new ArrayList<>();

    protected SessionBookingsEntity() {}

    SessionBookingsEntity(UUID sessionId, Instant startsAt, int capacity, boolean cancelled) {
        this.sessionId = sessionId;
        this.startsAt = startsAt;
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
