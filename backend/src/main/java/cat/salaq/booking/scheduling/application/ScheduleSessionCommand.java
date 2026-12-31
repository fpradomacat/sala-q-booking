package cat.salaq.booking.scheduling.application;

import cat.salaq.booking.scheduling.domain.ActivityId;
import cat.salaq.booking.scheduling.domain.RoomId;
import java.time.Instant;
import java.util.UUID;

/**
 * Input of the "schedule a session" use case.
 *
 * @param capacity optional; the activity's default capacity is used when null
 */
public record ScheduleSessionCommand(
        ActivityId activityId, RoomId roomId, UUID instructorId, Instant startsAt, Integer capacity) {}
