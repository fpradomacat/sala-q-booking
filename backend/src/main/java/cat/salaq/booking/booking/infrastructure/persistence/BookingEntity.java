package cat.salaq.booking.booking.infrastructure.persistence;

import cat.salaq.booking.booking.domain.BookingStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "booking")
class BookingEntity {

    @Id private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id")
    private SessionBookingsEntity session;

    @Column(name = "client_id", nullable = false)
    private UUID clientId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private BookingStatus status;

    @Column(nullable = false)
    private int position;

    @Column(name = "requested_at", nullable = false)
    private Instant requestedAt;

    protected BookingEntity() {}

    BookingEntity(UUID id, SessionBookingsEntity session, UUID clientId, BookingStatus status, int position, Instant requestedAt) {
        this.id = id;
        this.session = session;
        this.clientId = clientId;
        this.status = status;
        this.position = position;
        this.requestedAt = requestedAt;
    }

    UUID getId() {
        return id;
    }

    SessionBookingsEntity getSession() {
        return session;
    }

    UUID getClientId() {
        return clientId;
    }

    BookingStatus getStatus() {
        return status;
    }

    void setStatus(BookingStatus status) {
        this.status = status;
    }

    int getPosition() {
        return position;
    }

    Instant getRequestedAt() {
        return requestedAt;
    }
}
