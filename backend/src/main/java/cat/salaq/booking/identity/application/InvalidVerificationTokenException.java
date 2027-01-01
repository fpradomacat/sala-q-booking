package cat.salaq.booking.identity.application;

/** The verification link is unknown, already used or expired. */
public class InvalidVerificationTokenException extends RuntimeException {

    public InvalidVerificationTokenException() {
        super("The verification link is not valid or has expired");
    }
}
