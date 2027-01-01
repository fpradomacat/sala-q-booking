package cat.salaq.booking.scheduling.application;

import cat.salaq.booking.scheduling.domain.ActivityId;
import cat.salaq.booking.scheduling.domain.RoomId;
import java.time.Instant;
import java.util.UUID;

/**
 * Input of the "schedule a session" use case.
 *
 * @param capacity optional; the activity's default capacity is used when null
 * @param instructions optional special indications, sent to each person who books
 */
public record ScheduleSessionCommand(
        ActivityId activityId,
        RoomId roomId,
        UUID instructorId,
        Instant startsAt,
        Integer capacity,
        String instructions) {

    public ScheduleSessionCommand(
            ActivityId activityId, RoomId roomId, UUID instructorId, Instant startsAt, Integer capacity) {
        this(activityId, roomId, instructorId, startsAt, capacity, null);
    }
}
