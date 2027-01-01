package cat.salaq.booking.scheduling.application;

import cat.salaq.booking.scheduling.domain.SessionId;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Use case: change the special indications of a session, or of it and the later ones of its
 * series. Admins may change any session; an instructor only their own.
 */
@Service
public class ChangeSessionInstructionsService {

    private final SessionRepository sessions;
    private final Clock clock;

    public ChangeSessionInstructionsService(SessionRepository sessions, Clock clock) {
        this.sessions = sessions;
        this.clock = clock;
    }

    @Transactional
    public void change(SessionId id, String instructions, Requester requester, SessionScope scope) {
        var session = sessions.findById(id).orElseThrow(() -> new NotFoundException("Session not found"));
        var targets = scope.targets(sessions, session);
        for (var target : targets) {
            if (!requester.mayRun(target.instructorId())) {
                throw new ForbiddenException("Only an admin or the session's instructor can change its indications");
            }
        }
        for (var target : targets) {
            sessions.save(target.withInstructions(instructions, clock.instant()));
        }
    }
}
