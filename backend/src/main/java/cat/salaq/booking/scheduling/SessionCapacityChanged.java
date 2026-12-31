package cat.salaq.booking.scheduling;

import java.util.UUID;

/**
 * Published when the capacity of a session has changed. Listeners may veto the change by
 * throwing {@link CapacityChangeRejected}, which rolls the change back (R8).
 */
public record SessionCapacityChanged(UUID sessionId, int capacity) {}
