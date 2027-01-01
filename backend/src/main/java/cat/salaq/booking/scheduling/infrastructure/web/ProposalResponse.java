package cat.salaq.booking.scheduling.infrastructure.web;

import cat.salaq.booking.scheduling.application.ProposalSummary;
import java.time.Instant;
import java.util.UUID;

/**
 * A proposed session. {@code capacity} is what the instructor chose; the review screen says so.
 */
record ProposalResponse(
        UUID id,
        UUID seriesId,
        String activityName,
        UUID instructorId,
        String instructorName,
        Instant startsAt,
        Instant endsAt,
        int capacity,
        String status,
        String instructions,
        String rejectionReason,
        String repeats,
        boolean openEnded) {

    static ProposalResponse from(ProposalSummary p) {
        return new ProposalResponse(
                p.id().value(), p.seriesId(), p.activityName(), p.instructorId(), p.instructorName(), p.startsAt(),
                p.endsAt(), p.capacity(), p.status().name(), p.instructions(), p.rejectionReason(),
                p.repeats().name(), p.openEnded());
    }
}
