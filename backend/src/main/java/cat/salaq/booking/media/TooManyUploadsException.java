package cat.salaq.booking.media;

/** Too many uploads in the last hour; try again after {@link #retryAfterSeconds()}. */
public class TooManyUploadsException extends RuntimeException {

    private final long retryAfterSeconds;

    public TooManyUploadsException(long retryAfterSeconds) {
        super("Too many uploads. Try again later.");
        this.retryAfterSeconds = Math.max(1, retryAfterSeconds);
    }

    public long retryAfterSeconds() {
        return retryAfterSeconds;
    }
}
