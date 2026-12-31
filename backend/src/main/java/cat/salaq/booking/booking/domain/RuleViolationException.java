package cat.salaq.booking.booking.domain;

/** Thrown when a business rule of the booking domain would be broken. */
public class RuleViolationException extends RuntimeException {

    public RuleViolationException(String message) {
        super(message);
    }
}
