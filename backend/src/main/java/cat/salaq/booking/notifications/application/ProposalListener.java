package cat.salaq.booking.notifications.application;

import cat.salaq.booking.identity.UserDirectory;
import cat.salaq.booking.scheduling.ProposalResolved;
import cat.salaq.booking.scheduling.SessionsProposed;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Tells the administrators when an instructor proposes sessions, and the instructor what was
 * decided. Runs after the change committed and on its own thread; failures are logged only.
 */
@Component
class ProposalListener {

    private static final Logger log = LoggerFactory.getLogger(ProposalListener.class);

    private final UserDirectory users;
    private final EmailGateway gateway;
    private final String reviewLink;

    ProposalListener(UserDirectory users, EmailGateway gateway, @Value("${salaq.public-url}") String publicUrl) {
        this.users = users;
        this.gateway = gateway;
        this.reviewLink = (publicUrl.endsWith("/") ? publicUrl.substring(0, publicUrl.length() - 1) : publicUrl)
                + "/admin/proposals";
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    void on(SessionsProposed proposed) {
        try {
            var instructor = users.summaries(List.of(proposed.instructorId())).stream().findFirst();
            var who = instructor.map(i -> i.displayName()).orElse("?");
            for (var admin : users.administrators()) {
                gateway.send(
                        NoticeMessages.proposalReceived(
                                admin.email(), admin.firstName(), admin.language(), who, proposed.activityName(),
                                proposed.startsAt(), proposed.capacity(), reviewLink, proposed.openEnded(), proposed.duration()));
            }
        } catch (RuntimeException failure) {
            log.warn("Could not tell the administrators about a proposal by {}", proposed.instructorId(), failure);
        }
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    void on(ProposalResolved resolved) {
        try {
            users.summaries(List.of(resolved.instructorId())).stream()
                    .findFirst()
                    .ifPresent(
                            instructor ->
                                    gateway.send(
                                            NoticeMessages.proposalResolved(
                                                    instructor.email(), instructor.firstName(), instructor.language(), resolved.activityName(),
                                                    resolved.startsAt(), resolved.confirmed(), resolved.reason(), resolved.openEnded(), resolved.duration())));
        } catch (RuntimeException failure) {
            log.warn("Could not tell instructor {} about the decision on their proposal", resolved.instructorId(), failure);
        }
    }
}
