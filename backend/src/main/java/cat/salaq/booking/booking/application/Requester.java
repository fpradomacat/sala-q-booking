package cat.salaq.booking.booking.application;

import java.util.UUID;

/** Who is asking: the signed-in user and whether they are an administrator. */
public record Requester(UUID userId, boolean admin) {}
