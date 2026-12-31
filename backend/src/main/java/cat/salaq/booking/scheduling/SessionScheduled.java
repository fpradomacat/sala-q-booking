package cat.salaq.booking.scheduling;

import java.time.Instant;
import java.util.UUID;

/**
 * Published when a session has been scheduled. Part of the scheduling module's
 * public API: the booking module reacts to it (ADR-0002).
 *
 * @param instructorId who leads the session
 * @param roomMaxCapacity the most people the room holds; only an admin may go above the
 *     session's own capacity, and never above this (R9)
 */
public record SessionScheduled(
        UUID sessionId, UUID instructorId, Instant startsAt, int capacity, int roomMaxCapacity) {}
