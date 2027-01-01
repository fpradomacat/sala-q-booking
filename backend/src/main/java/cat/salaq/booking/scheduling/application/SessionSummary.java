package cat.salaq.booking.scheduling.application;

import cat.salaq.booking.scheduling.domain.ActivityId;
import cat.salaq.booking.scheduling.domain.SessionId;
import cat.salaq.booking.scheduling.domain.SessionStatus;
import java.time.Instant;
import java.util.UUID;

/** Read model of a session as shown in the calendar. */
public record SessionSummary(
        SessionId id,
        ActivityId activityId,
        String activityName,
        UUID instructorId,
        Instant startsAt,
        Instant endsAt,
        int capacity,
        SessionStatus status,
        String activityDescription,
        String instructorName,
        boolean hasInstructions,
        UUID seriesId,
        Long instructorPhotoVersion,
        Long activityPhotoVersion) {}
