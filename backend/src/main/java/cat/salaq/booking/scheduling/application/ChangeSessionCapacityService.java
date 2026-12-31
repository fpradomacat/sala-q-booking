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
        var session = sessions.findById(id).orElseThrow(() -> new NotFoundException("Session not found"));
        if (!requester.admin() && !session.instructorId().equals(requester.userId())) {
            throw new ForbiddenException("Only an admin or the session's instructor can change its capacity");
        }
        var room = rooms.findById(session.roomId()).orElseThrow(() -> new NotFoundException("Room not found"));
        sessions.save(session.withCapacity(newCapacity, room, clock.instant()));
        events.publishEvent(new SessionCapacityChanged(id.value(), newCapacity));
    }
}
