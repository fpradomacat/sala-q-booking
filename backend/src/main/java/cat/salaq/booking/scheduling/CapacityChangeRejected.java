package cat.salaq.booking.scheduling;

/**
 * Thrown by a listener of {@link SessionCapacityChanged} that cannot accept the new capacity,
 * for example because more people are already confirmed. Part of scheduling's public API so
 * other modules can raise it without scheduling knowing them.
 */
public class CapacityChangeRejected extends RuntimeException {

    public CapacityChangeRejected(String message) {
        super(message);
    }
}
