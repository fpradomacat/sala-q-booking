package cat.salaq.booking.identity.application;

/** Deliberately vague: it never says whether the e-mail or the password was wrong. */
public class InvalidCredentialsException extends RuntimeException {

    public InvalidCredentialsException() {
        super("Invalid credentials");
    }
}
