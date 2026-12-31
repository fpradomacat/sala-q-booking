package cat.salaq.booking.notifications.infrastructure;

import cat.salaq.booking.notifications.application.Email;
import cat.salaq.booking.notifications.application.EmailGateway;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Default: nothing leaves the machine; the subject is logged so development shows what would go. */
@Component
@ConditionalOnProperty(name = "salaq.mail.enabled", havingValue = "false", matchIfMissing = true)
class LoggingEmailGateway implements EmailGateway {

    private static final Logger log = LoggerFactory.getLogger(LoggingEmailGateway.class);

    @Override
    public void send(Email email) {
        log.info("E-mail (not sent, salaq.mail.enabled=false) to a client: {}", email.subject());
    }
}
