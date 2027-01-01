package cat.salaq.booking.media;

/** The upload is not a picture we accept (type, size, pixels or unreadable). */
public class InvalidImageException extends RuntimeException {

    public InvalidImageException(String message) {
        super(message);
    }
}
