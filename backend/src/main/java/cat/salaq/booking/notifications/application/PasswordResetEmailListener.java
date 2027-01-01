package cat.salaq.booking.notifications.application;

import cat.salaq.booking.identity.PasswordResetRequested;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** Sends the "reset your password" message once the token is saved, on its own thread. */
@Component
class PasswordResetEmailListener {

    private static final Logger log = LoggerFactory.getLogger(PasswordResetEmailListener.class);

    private final EmailGateway gateway;
    private final String publicUrl;

    PasswordResetEmailListener(EmailGateway gateway, @Value("${salaq.public-url}") String publicUrl) {
        this.gateway = gateway;
        this.publicUrl = publicUrl.endsWith("/") ? publicUrl.substring(0, publicUrl.length() - 1) : publicUrl;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    void on(PasswordResetRequested request) {
        try {
            send(request);
        } catch (RuntimeException failure) {
            // The token is a secret: log who it was for, never the event itself.
            log.warn("Could not send the password reset e-mail for user {}", request.userId(), failure);
        }
    }

    void send(PasswordResetRequested request) {
        var link = publicUrl + "/reset-password?token=" + request.token();
        gateway.send(NoticeMessages.passwordReset(request.email(), request.firstName(), request.language(), link));
    }
}
