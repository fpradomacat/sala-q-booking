package cat.salaq.booking.scheduling.application;

import cat.salaq.booking.scheduling.SessionScheduled;
import cat.salaq.booking.scheduling.domain.Occurrences;
import cat.salaq.booking.scheduling.domain.Session;
import cat.salaq.booking.scheduling.domain.SessionId;
import cat.salaq.booking.scheduling.domain.SessionStatus;
import java.time.Clock;
import java.time.LocalDate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Use case: keeps open-ended series on the calendar. Each series shows the next
 * {@link Occurrences#HORIZON_DAYS} days; as time passes this adds the sessions that have come into
 * range, copying the latest one (so a change of indications carries on). A series with no confirmed
 * session left ahead (cancelled, or still waiting for approval) is left alone, and a date that
 * would clash with another session is skipped rather than double-booked.
 */
@Service
public class SeriesExtensionService {

    private static final Logger log = LoggerFactory.getLogger(SeriesExtensionService.class);

    private final SessionRepository sessions;
    private final SeriesRegistry series;
    private final RoomRepository rooms;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public SeriesExtensionService(
            SessionRepository sessions, SeriesRegistry series, RoomRepository rooms, ApplicationEventPublisher events, Clock clock) {
        this.sessions = sessions;
        this.series = series;
        this.rooms = rooms;
        this.events = events;
        this.clock = clock;
    }

    /** Extends every open-ended series; returns how many sessions were added. */
    @Transactional
    public int extendAll() {
        return series.openEnded().stream().mapToInt(this::extend).sum();
    }

    private int extend(SeriesRegistry.Info info) {
        var now = clock.instant();
        var last = sessions.findLastInSeries(info.id());
        boolean alive = sessions.findLiveInSeriesFrom(info.id(), now).stream().anyMatch(s -> s.status() == SessionStatus.SCHEDULED);
        if (last.isEmpty() || !alive) {
            return 0;
        }
        var template = last.get();
        var room = rooms.findById(template.roomId()).orElse(null);
        if (room == null) {
            return 0;
        }
        var until = LocalDate.ofInstant(now, ScheduleSessionService.VENUE_ZONE).plusDays(Occurrences.HORIZON_DAYS);
        var added = new java.util.ArrayList<Session>();
        for (var starts : Occurrences.upTo(info.firstStartsAt(), info.kind(), until, ScheduleSessionService.VENUE_ZONE)) {
            if (!starts.isAfter(template.startsAt())) {
                continue;
            }
            var session =
                    new Session(
                            SessionId.newId(), template.activityId(), template.roomId(), template.instructorId(), starts,
                            template.duration(), template.capacity(), SessionStatus.SCHEDULED, template.instructions(),
                            info.id(), template.proposedBy(), null);
            var clashes = sessions.findLiveOverlapping(session.roomId(), session.instructorId(), session.startsAt(), session.endsAt());
            if (clashes.isEmpty()) {
                added.add(session);
            } else {
                log.warn("Series {} skips {}: the room or the instructor is busy", info.id(), starts);
            }
        }
        sessions.saveAll(added);
        added.forEach(
                s -> events.publishEvent(new SessionScheduled(s.id().value(), s.instructorId(), s.startsAt(), s.capacity(), room.maxCapacity())));
        return added.size();
    }
}
