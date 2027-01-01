package cat.salaq.booking.scheduling.application;

import cat.salaq.booking.scheduling.domain.SessionId;
import cat.salaq.booking.scheduling.domain.SessionStatus;
import java.time.Instant;
import java.util.UUID;

/**
 * A proposed session as the administrator reviews it and the instructor follows it. The capacity is
 * the one the instructor chose ({@code proposedBy}), so the reviewer knows whose number it is.
 */
public record ProposalSummary(
        SessionId id,
        UUID seriesId,
        String activityName,
        UUID instructorId,
        String instructorName,
        Instant startsAt,
        Instant endsAt,
        int capacity,
        SessionStatus status,
        String instructions,
        String rejectionReason,
        cat.salaq.booking.scheduling.domain.Recurrence.Kind repeats,
        boolean openEnded) {}
