package cat.salaq.booking.notifications.application;

/** A message ready to send. */
public record Email(String to, String subject, String body) {}
