package cat.salaq.booking.booking.application;

import cat.salaq.booking.booking.domain.BookingStatus;
import java.time.Instant;
import java.util.UUID;

/** A client's booking as shown in their own list. */
public record MyBooking(UUID bookingId, UUID sessionId, Instant startsAt, BookingStatus status) {}
