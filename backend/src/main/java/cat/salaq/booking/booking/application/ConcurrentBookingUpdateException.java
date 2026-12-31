package cat.salaq.booking.booking.application;

/** Someone else changed the same session at the same time; the operation can be retried. */
public class ConcurrentBookingUpdateException extends RuntimeException {

    public ConcurrentBookingUpdateException(Throwable cause) {
        super("The session was modified concurrently", cause);
    }
}
