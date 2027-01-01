package cat.salaq.booking.scheduling.application;

import cat.salaq.booking.scheduling.domain.ActivityId;
import cat.salaq.booking.scheduling.domain.Recurrence;
import cat.salaq.booking.scheduling.domain.RoomId;
import java.time.Instant;
import java.util.UUID;

/**
 * Input of the "schedule a session" use case.
 *
 * @param activityId an existing activity; or give {@code activityName} instead
 * @param roomId optional while the centre has a single room
 * @param capacity optional; the activity's default capacity is used when null
 * @param instructions optional special indications, sent to each person who books
 * @param recurrence how often it repeats; a single session when null
 * @param activityName the activity as the instructor typed it: one of their own activities with
 *     that name (ignoring case) or, when there is none, a new one
 * @param durationMinutes how long the session lasts; the activity's usual duration when null
 */
public record ScheduleSessionCommand(
        ActivityId activityId,
        RoomId roomId,
        UUID instructorId,
        Instant startsAt,
        Integer capacity,
        String instructions,
        Recurrence recurrence,
        String activityName,
        Integer durationMinutes) {

    public ScheduleSessionCommand {
        recurrence = recurrence == null ? Recurrence.once() : recurrence;
    }

    public ScheduleSessionCommand(
            ActivityId activityId,
            RoomId roomId,
            UUID instructorId,
            Instant startsAt,
            Integer capacity,
            String instructions,
            Recurrence recurrence) {
        this(activityId, roomId, instructorId, startsAt, capacity, instructions, recurrence, null, null);
    }

    public ScheduleSessionCommand(
            ActivityId activityId, RoomId roomId, UUID instructorId, Instant startsAt, Integer capacity) {
        this(activityId, roomId, instructorId, startsAt, capacity, null, null);
    }

    public ScheduleSessionCommand(
            ActivityId activityId,
            RoomId roomId,
            UUID instructorId,
            Instant startsAt,
            Integer capacity,
            String instructions) {
        this(activityId, roomId, instructorId, startsAt, capacity, instructions, null);
    }
}
