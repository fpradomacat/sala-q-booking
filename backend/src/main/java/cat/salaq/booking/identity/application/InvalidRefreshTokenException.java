package cat.salaq.booking.identity.application;

/** The refresh token is unknown, expired or already used. */
public class InvalidRefreshTokenException extends RuntimeException {

    public InvalidRefreshTokenException() {
        super("The session is no longer valid");
    }
}
