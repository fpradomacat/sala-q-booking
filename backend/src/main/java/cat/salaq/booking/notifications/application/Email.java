package cat.salaq.booking.notifications.application;

/** A message ready to send: plain text for any client, and the designed HTML version. */
public record Email(String to, String subject, String body, String html) {

    /** Text only (tests and simple uses). */
    public Email(String to, String subject, String body) {
        this(to, subject, body, null);
    }
}
