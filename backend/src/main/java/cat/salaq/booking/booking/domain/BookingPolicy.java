package cat.salaq.booking.booking.domain;

import java.time.Duration;

/**
 * The configurable values of the booking rules (R4 and R6), in one place.
 *
 * @param cancellationDeadline how long before the start a client may still cancel (R4)
 * @param promotionCutoff how long before the start the waiting list stops being promoted (R6)
 */
public record BookingPolicy(Duration cancellationDeadline, Duration promotionCutoff) {

    public static BookingPolicy defaults() {
        return new BookingPolicy(Duration.ofHours(24), Duration.ofHours(2));
    }
}
