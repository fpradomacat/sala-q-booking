package cat.salaq.booking.scheduling.application;

/** The signed-in person is not allowed to do this. */
public class ForbiddenException extends RuntimeException {

    public ForbiddenException(String message) {
        super(message);
    }
}
