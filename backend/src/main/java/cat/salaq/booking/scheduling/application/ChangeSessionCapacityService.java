package cat.salaq.booking.scheduling.application;

import cat.salaq.booking.scheduling.SessionCapacityChanged;
import cat.salaq.booking.scheduling.domain.SessionId;
import java.time.Clock;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Use case: change the capacity of a session (R11). Admins may change any session; an
 * instructor only their own. The booking module is told through an event and may refuse
 * to go below the people already confirmed (R8), which undoes the whole change.
 */
@Service
public class ChangeSessionCapacityService {

    private final SessionRepository sessions;
    private final RoomRepository rooms;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public ChangeSessionCapacityService(
            SessionRepository sessions, RoomRepository rooms, ApplicationEventPublisher events, Clock clock) {
        this.sessions = sessions;
        this.rooms = rooms;
        this.events = events;
        this.clock = clock;
    }

    @Transactional
    public void change(SessionId id, int newCapacity, Requester requester) {
        change(id, newCapacity, requester, SessionScope.THIS);
    }

    /** All or nothing: if any of the sessions refuses, none changes. */
    @Transactional
    public void change(SessionId id, int newCapacity, Requester requester, SessionScope scope) {
        var session = sessions.findById(id).orElseThrow(() -> new NotFoundException("Session not found"));
        var targets = scope.targets(sessions, session);
        for (var target : targets) {
            if (!requester.mayRun(target.instructorId())) {
                throw new ForbiddenException("Only an admin or the session's instructor can change its capacity");
            }
        }
        var room = rooms.findById(session.roomId()).orElseThrow(() -> new NotFoundException("Room not found"));
        for (var target : targets) {
            sessions.save(target.withCapacity(newCapacity, room, clock.instant()));
            if (target.status() == cat.salaq.booking.scheduling.domain.SessionStatus.SCHEDULED) {
                events.publishEvent(new SessionCapacityChanged(target.id().value(), newCapacity));
            }
        }
    }
}
