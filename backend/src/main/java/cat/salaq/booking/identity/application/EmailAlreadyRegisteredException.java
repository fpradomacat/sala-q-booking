package cat.salaq.booking.identity.application;

public class EmailAlreadyRegisteredException extends RuntimeException {

    public EmailAlreadyRegisteredException() {
        super("This e-mail address is already registered");
    }
}
