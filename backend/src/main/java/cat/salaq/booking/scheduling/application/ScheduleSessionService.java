package cat.salaq.booking.scheduling.application;

import cat.salaq.booking.identity.UserDirectory;
import cat.salaq.booking.scheduling.SessionScheduled;
import cat.salaq.booking.scheduling.domain.Activity;
import cat.salaq.booking.scheduling.domain.Room;
import cat.salaq.booking.scheduling.domain.RuleViolationException;
import cat.salaq.booking.scheduling.domain.Session;
import cat.salaq.booking.scheduling.domain.SessionId;
import java.time.Clock;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Use case: schedule a new session of an activity in a room. */
@Service
public class ScheduleSessionService {

    private final SessionRepository sessions;
    private final ActivityRepository activities;
    private final RoomRepository rooms;
    private final ApplicationEventPublisher events;
    private final UserDirectory userDirectory;
    private final Clock clock;

    public ScheduleSessionService(
            SessionRepository sessions,
            ActivityRepository activities,
            RoomRepository rooms,
            ApplicationEventPublisher events,
            UserDirectory userDirectory,
            Clock clock) {
        this.sessions = sessions;
        this.activities = activities;
        this.rooms = rooms;
        this.events = events;
        this.userDirectory = userDirectory;
        this.clock = clock;
    }

    @Transactional
    public SessionId schedule(ScheduleSessionCommand command) {
        Activity activity =
                activities
                        .findById(command.activityId())
                        .orElseThrow(() -> new NotFoundException("Activity not found"));
        Room room =
                rooms.findById(command.roomId())
                        .orElseThrow(() -> new NotFoundException("Room not found"));
        if (!userDirectory.canLeadSessions(command.instructorId())) {
            throw new RuleViolationException("The instructor does not exist or cannot lead sessions");
        }
        var now = clock.instant();

        Session session =
                command.capacity() == null
                        ? Session.schedule(
                                activity, room, command.instructorId(), command.startsAt(), now)
                        : Session.schedule(
                                activity,
                                room,
                                command.instructorId(),
                                command.startsAt(),
                                command.capacity(),
                                now);

        sessions.save(session);
        events.publishEvent(
                new SessionScheduled(
                        session.id().value(),
                        session.instructorId(),
                        session.startsAt(),
                        session.capacity(),
                        room.maxCapacity()));
        return session.id();
    }
}
