package cat.salaq.booking.notifications.application;

import cat.salaq.booking.booking.BookingNotice;
import cat.salaq.booking.identity.UserDirectory;
import cat.salaq.booking.scheduling.SessionLookup;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Turns what happened to a booking into an e-mail. It runs only after the change committed,
 * and on its own thread, so a slow or broken mail server can neither undo a booking nor make
 * the person wait. A failure is logged, never thrown back.
 */
@Component
class BookingNoticeListener {

    private static final Logger log = LoggerFactory.getLogger(BookingNoticeListener.class);

    private final UserDirectory users;
    private final SessionLookup sessions;
    private final EmailGateway gateway;
    private final String classLink;

    BookingNoticeListener(UserDirectory users, SessionLookup sessions, EmailGateway gateway, @Value("${salaq.public-url}") String publicUrl) {
        this.classLink = (publicUrl.endsWith("/") ? publicUrl.substring(0, publicUrl.length() - 1) : publicUrl) + "/class/";
        this.users = users;
        this.sessions = sessions;
        this.gateway = gateway;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    void on(BookingNotice notice) {
        try {
            handle(notice);
        } catch (RuntimeException failure) {
            log.warn("Could not send the {} e-mail for session {}", notice.kind(), notice.sessionId(), failure);
        }
    }

    void handle(BookingNotice notice) {
        var person = users.summaries(List.of(notice.clientId())).stream().findFirst();
        var session = sessions.find(notice.sessionId());
        if (person.isEmpty() || session.isEmpty()) {
            return;
        }
        gateway.send(
                NoticeMessages.compose(
                        notice.kind(),
                        person.get().email(),
                        person.get().firstName(),
                        person.get().language(),
                        session.get().activityName(),
                        session.get().startsAt(),
                        session.get().endsAt(),
                        session.get().instructions(),
                        classLink + notice.sessionId()));
    }
}
