package cat.salaq.booking.booking.application;

import java.util.UUID;

/** How full a session is. Only counts: no information about who booked. */
public record SessionAvailability(UUID sessionId, int confirmed, int waiting) {}
