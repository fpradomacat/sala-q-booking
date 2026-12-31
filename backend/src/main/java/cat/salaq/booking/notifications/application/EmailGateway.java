package cat.salaq.booking.notifications.application;

/** Port: however e-mail actually leaves the system. */
public interface EmailGateway {

    void send(Email email);
}
