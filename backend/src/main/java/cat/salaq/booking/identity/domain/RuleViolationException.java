package cat.salaq.booking.identity.domain;

/** Thrown when a business rule of the identity domain would be broken. */
public class RuleViolationException extends RuntimeException {

    public RuleViolationException(String message) {
        super(message);
    }
}
