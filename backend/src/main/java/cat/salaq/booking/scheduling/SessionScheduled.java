package cat.salaq.booking.scheduling;

import java.time.Instant;
import java.util.UUID;

/**
 * Published when a session has been scheduled. Part of the scheduling module's
 * public API: the booking module reacts to it (ADR-0002).
 */
public record SessionScheduled(UUID sessionId, Instant startsAt, int capacity) {}
