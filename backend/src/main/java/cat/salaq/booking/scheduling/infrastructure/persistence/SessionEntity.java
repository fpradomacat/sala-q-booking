package cat.salaq.booking.scheduling.infrastructure.persistence;

import cat.salaq.booking.scheduling.domain.SessionStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "session")
class SessionEntity {

    @Id private UUID id;

    @Column(name = "activity_id", nullable = false)
    private UUID activityId;

    @Column(name = "room_id", nullable = false)
    private UUID roomId;

    @Column(name = "instructor_id", nullable = false)
    private UUID instructorId;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    @Column(name = "duration_minutes", nullable = false)
    private int durationMinutes;

    @Column(nullable = false)
    private int capacity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SessionStatus status;

    private String instructions;

    @Column(name = "ends_at", nullable = false)
    private Instant endsAt;

    @Column(name = "series_id")
    private UUID seriesId;

    @Column(name = "proposed_by")
    private UUID proposedBy;

    @Column(name = "rejection_reason")
    private String rejectionReason;

    protected SessionEntity() {}

    SessionEntity(
            UUID id,
            UUID activityId,
            UUID roomId,
            UUID instructorId,
            Instant startsAt,
            int durationMinutes,
            int capacity,
            SessionStatus status,
            String instructions,
            Instant endsAt,
            UUID seriesId,
            UUID proposedBy,
            String rejectionReason) {
        this.id = id;
        this.activityId = activityId;
        this.roomId = roomId;
        this.instructorId = instructorId;
        this.startsAt = startsAt;
        this.durationMinutes = durationMinutes;
        this.capacity = capacity;
        this.status = status;
        this.instructions = instructions;
        this.endsAt = endsAt;
        this.seriesId = seriesId;
        this.proposedBy = proposedBy;
        this.rejectionReason = rejectionReason;
    }

    UUID getId() {
        return id;
    }

    UUID getActivityId() {
        return activityId;
    }

    UUID getRoomId() {
        return roomId;
    }

    UUID getInstructorId() {
        return instructorId;
    }

    Instant getStartsAt() {
        return startsAt;
    }

    int getDurationMinutes() {
        return durationMinutes;
    }

    int getCapacity() {
        return capacity;
    }

    SessionStatus getStatus() {
        return status;
    }

    String getInstructions() {
        return instructions;
    }

    UUID getSeriesId() {
        return seriesId;
    }

    UUID getProposedBy() {
        return proposedBy;
    }

    String getRejectionReason() {
        return rejectionReason;
    }
}
