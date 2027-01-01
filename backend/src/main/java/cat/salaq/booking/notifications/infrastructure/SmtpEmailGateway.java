package cat.salaq.booking.notifications.infrastructure;

import cat.salaq.booking.notifications.application.Email;
import cat.salaq.booking.notifications.application.EmailGateway;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import jakarta.mail.MessagingException;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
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
        var message = sender.createMimeMessage();
        try {
            var helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(from);
            helper.setTo(email.to());
            helper.setSubject(email.subject());
            if (email.html() == null) {
                helper.setText(email.body(), false);
            } else {
                helper.setText(email.body(), email.html()); // plain text first, HTML as the preferred part
            }
        } catch (MessagingException failure) {
            throw new MailPreparationException("Could not build the e-mail", failure);
        }
        sender.send(message);
    }
}
