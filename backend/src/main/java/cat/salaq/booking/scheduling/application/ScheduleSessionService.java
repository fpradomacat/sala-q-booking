package cat.salaq.booking.scheduling.application;

import cat.salaq.booking.identity.UserDirectory;
import cat.salaq.booking.scheduling.SessionScheduled;
import cat.salaq.booking.scheduling.SessionsProposed;
import cat.salaq.booking.scheduling.domain.Activity;
import cat.salaq.booking.scheduling.domain.ActivityId;
import cat.salaq.booking.scheduling.domain.Room;
import cat.salaq.booking.scheduling.domain.RuleViolationException;
import cat.salaq.booking.scheduling.domain.Session;
import cat.salaq.booking.scheduling.domain.SessionId;
import java.time.Clock;
import java.time.Duration;
import org.springframework.context.ApplicationEventPublisher;
import cat.salaq.booking.scheduling.domain.Occurrences;
import java.util.UUID;
import java.util.List;
import java.util.ArrayList;
import java.time.ZoneId;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Use case: schedule a new session of an activity in a room. */
@Service
public class ScheduleSessionService {

    /** Recurring sessions keep the same wall-clock time all year. */
    static final ZoneId VENUE_ZONE = ZoneId.of("Europe/Madrid");
    private static final int MAX_ACTIVITY_NAME = 100;

    private final SessionRepository sessions;
    private final ActivityRepository activities;
    private final RoomRepository rooms;
    private final ApplicationEventPublisher events;
    private final UserDirectory userDirectory;
    private final Clock clock;
    private final SeriesRegistry series;

    public ScheduleSessionService(
            SessionRepository sessions,
            ActivityRepository activities,
            RoomRepository rooms,
            ApplicationEventPublisher events,
            UserDirectory userDirectory,
            Clock clock,
            SeriesRegistry series) {
        this.series = series;
        this.sessions = sessions;
        this.activities = activities;
        this.rooms = rooms;
        this.events = events;
        this.userDirectory = userDirectory;
        this.clock = clock;
    }

    /** Schedules one session; a recurrence in the command is honoured and the first session returned. */
    @Transactional
    public SessionId schedule(ScheduleSessionCommand command) {
        return scheduleAll(command).getFirst();
    }

    /**
     * Schedules a session or a whole series, all or nothing. Every session is checked against the
     * live ones: a room used twice or an instructor in two places at once rejects the whole request.
     *
     * @throws SchedulingConflictException naming each clashing date
     */
    @Transactional
    public List<SessionId> scheduleAll(ScheduleSessionCommand command) {
        return create(command, false);
    }

    /**
     * An instructor proposes a session or series: it is stored as pending (holding its slot, with
     * the same conflict rules) and an administrator is told. Nothing is announced to the booking
     * module until it is confirmed.
     */
    @Transactional
    public List<SessionId> propose(ScheduleSessionCommand command) {
        return create(command, true);
    }

    private List<SessionId> create(ScheduleSessionCommand command, boolean proposal) {
        if (!userDirectory.canLeadSessions(command.instructorId())) {
            throw new RuleViolationException("The instructor does not exist or cannot lead sessions");
        }
        Room room = roomFor(command);
        Activity activity = activityFor(command, room, proposal);
        var now = clock.instant();
        var starts = Occurrences.of(command.startsAt(), command.recurrence(), VENUE_ZONE);
        var openEnded = command.recurrence().openEnded();
        var seriesId = starts.size() > 1 || openEnded ? UUID.randomUUID() : null;
        int capacity = command.capacity() == null ? activity.defaultCapacity() : command.capacity();

        List<Session> created =
                starts.stream()
                        .map(
                                startsAt ->
                                        (proposal ? Session.propose(activity, room, command.instructorId(), startsAt, capacity, command.instructions(), seriesId, now)
                                                : Session.schedule(activity, room, command.instructorId(), startsAt, capacity, command.instructions(), seriesId, now)))
                        .toList();
        rejectClashes(created, room, command.instructorId());

        sessions.saveAll(created);
        if (seriesId != null) {
            series.register(new SeriesRegistry.Info(seriesId, command.recurrence().kind(), openEnded, starts.getFirst()));
        }
        if (proposal) {
            events.publishEvent(
                    new SessionsProposed(
                            command.instructorId(),
                            activity.name(),
                            created.stream().map(Session::startsAt).toList(),
                            capacity,
                            openEnded,
                            activity.duration()));
            return created.stream().map(Session::id).toList();
        }
        created.forEach(
                session ->
                        events.publishEvent(
                                new SessionScheduled(
                                        session.id().value(),
                                        session.instructorId(),
                                        session.startsAt(),
                                        session.capacity(),
                                        room.maxCapacity())));
        return created.stream().map(Session::id).toList();
    }

    /** The room asked for or, while the centre has just one, that one. */
    private Room roomFor(ScheduleSessionCommand command) {
        if (command.roomId() != null) {
            return rooms.findById(command.roomId()).orElseThrow(() -> new NotFoundException("Room not found"));
        }
        var all = rooms.findAll();
        if (all.size() != 1) {
            throw new RuleViolationException("Say which room");
        }
        return all.getFirst();
    }

    /**
     * An existing activity, or the instructor's own one with the typed name (created on the spot
     * when there is none). Sessions last as long as asked, whatever the activity's usual length.
     */
    private Activity activityFor(ScheduleSessionCommand command, Room room, boolean proposal) {
        Activity activity;
        if (command.activityId() != null) {
            activity = activities.findById(command.activityId()).orElseThrow(() -> new NotFoundException("Activity not found"));
            if (proposal && !activity.ownerId().equals(command.instructorId())) {
                throw new ForbiddenException("An instructor proposes sessions of their own activities only");
            }
        } else {
            var name = command.activityName() == null ? "" : command.activityName().strip();
            if (name.isEmpty() || name.length() > MAX_ACTIVITY_NAME) {
                throw new RuleViolationException("The activity needs a name of up to %d characters".formatted(MAX_ACTIVITY_NAME));
            }
            activity =
                    activities.findByOwner(command.instructorId()).stream()
                            .filter(own -> own.name().equalsIgnoreCase(name))
                            .findFirst()
                            .orElseGet(() -> createActivity(command, room, name));
        }
        var minutes = command.durationMinutes();
        return minutes == null || minutes == activity.duration().toMinutes() ? activity : activity.withDuration(Duration.ofMinutes(minutes));
    }

    private Activity createActivity(ScheduleSessionCommand command, Room room, String name) {
        int capacity = command.capacity() == null ? room.maxCapacity() : command.capacity();
        int minutes = command.durationMinutes() == null ? 60 : command.durationMinutes();
        var created =
                new Activity(ActivityId.newId(), command.instructorId(), name, "", Math.min(capacity, room.maxCapacity()), Duration.ofMinutes(minutes));
        activities.save(created);
        return created;
    }

    private void rejectClashes(List<Session> created, Room room, UUID instructorId) {
        var from = created.getFirst().startsAt();
        var to = created.getLast().endsAt();
        var existing = sessions.findLiveOverlapping(room.id(), instructorId, from, to);
        var conflicts = new ArrayList<SchedulingConflictException.Conflict>();
        for (var wanted : created) {
            for (var other : existing) {
                boolean overlaps = other.startsAt().isBefore(wanted.endsAt()) && other.endsAt().isAfter(wanted.startsAt());
                if (!overlaps) {
                    continue;
                }
                if (other.roomId().equals(wanted.roomId())) {
                    conflicts.add(new SchedulingConflictException.Conflict(wanted.startsAt(), SchedulingConflictException.Cause.ROOM));
                }
                if (other.instructorId().equals(wanted.instructorId())) {
                    conflicts.add(new SchedulingConflictException.Conflict(wanted.startsAt(), SchedulingConflictException.Cause.INSTRUCTOR));
                }
            }
        }
        if (!conflicts.isEmpty()) {
            throw new SchedulingConflictException(conflicts);
        }
    }
}
