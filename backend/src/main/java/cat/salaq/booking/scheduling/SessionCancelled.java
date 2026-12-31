package cat.salaq.booking.scheduling;

import java.util.UUID;

/**
 * Published when a session has been cancelled. Part of the scheduling module's
 * public API: the booking module reacts to it (ADR-0002).
 */
public record SessionCancelled(UUID sessionId) {}
