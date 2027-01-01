package cat.salaq.booking.scheduling.infrastructure.web;

import cat.salaq.booking.scheduling.application.SessionSummary;
import java.time.Instant;
import java.util.UUID;

/** JSON shape of a calendar entry. Kept apart from the domain on purpose. */
record SessionResponse(
        UUID id,
        UUID activityId,
        String activityName,
        UUID instructorId,
        Instant startsAt,
        Instant endsAt,
        int capacity,
        String status,
        String activityDescription,
        String instructorName,
        boolean hasInstructions,
        UUID seriesId,
        Long instructorPhotoVersion,
        Long activityPhotoVersion) {

    static SessionResponse from(SessionSummary summary) {
        return new SessionResponse(
                summary.id().value(),
                summary.activityId().value(),
                summary.activityName(),
                summary.instructorId(),
                summary.startsAt(),
                summary.endsAt(),
                summary.capacity(),
                summary.status().name(),
                summary.activityDescription(),
                summary.instructorName(),
                summary.hasInstructions(),
                summary.seriesId(),
                summary.instructorPhotoVersion(),
                summary.activityPhotoVersion());
    }
}
