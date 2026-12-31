package cat.salaq.booking.scheduling.application;

/** Thrown when a use case refers to something that does not exist. */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }
}
