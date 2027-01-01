package cat.salaq.booking.booking.application;

/** A client who has not confirmed their e-mail address tried to book. */
public class EmailNotVerifiedException extends RuntimeException {

    public EmailNotVerifiedException() {
        super("Confirm your e-mail address before booking");
    }
}
