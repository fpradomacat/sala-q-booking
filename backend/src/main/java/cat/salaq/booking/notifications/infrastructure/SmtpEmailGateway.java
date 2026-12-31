package cat.salaq.booking.notifications.infrastructure;

import cat.salaq.booking.notifications.application.Email;
import cat.salaq.booking.notifications.application.EmailGateway;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/** Sends through the SMTP server configured with {@code spring.mail.*}. */
@Component
@ConditionalOnProperty(name = "salaq.mail.enabled", havingValue = "true")
class SmtpEmailGateway implements EmailGateway {

    private final JavaMailSender sender;
    private final String from;

    SmtpEmailGateway(JavaMailSender sender, @Value("${salaq.mail.from}") String from) {
        this.sender = sender;
        this.from = from;
    }

    @Override
    public void send(Email email) {
        var message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(email.to());
        message.setSubject(email.subject());
        message.setText(email.body());
        sender.send(message);
    }
}
