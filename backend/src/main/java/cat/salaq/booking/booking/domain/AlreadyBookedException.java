package cat.salaq.booking.booking.domain;

/** R2: the client already holds an active booking (confirmed or waiting) in the session. */
public class AlreadyBookedException extends RuleViolationException {

    public AlreadyBookedException() {
        super("You already have a booking in this session");
    }
}
