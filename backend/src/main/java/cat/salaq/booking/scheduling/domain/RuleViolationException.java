package cat.salaq.booking.scheduling.domain;

/** Thrown when a business rule of the scheduling domain would be broken. */
public class RuleViolationException extends RuntimeException {

    public RuleViolationException(String message) {
        super(message);
    }
}
