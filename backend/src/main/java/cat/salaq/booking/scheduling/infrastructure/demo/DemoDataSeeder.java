package cat.salaq.booking.scheduling.infrastructure.demo;

import cat.salaq.booking.scheduling.application.ActivityRepository;
import cat.salaq.booking.scheduling.application.ScheduleSessionCommand;
import cat.salaq.booking.scheduling.application.ScheduleSessionService;
import cat.salaq.booking.scheduling.domain.Activity;
import cat.salaq.booking.scheduling.domain.ActivityId;
import cat.salaq.booking.scheduling.domain.RoomId;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.UUID;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Fills an empty database with example activities and four weeks of sessions, so
 * the app can be tried without any admin tooling. Only active with the
 * {@code demo} profile, and safe to run repeatedly.
 */
@Component
@Profile("demo")
@Order(2) // after the identity module has created the demo instructor
class DemoDataSeeder implements ApplicationRunner {

    private static final ZoneId VENUE_ZONE = ZoneId.of("Europe/Madrid");
    private static final RoomId SALA_Q = new RoomId(UUID.fromString("00000000-0000-0000-0000-00000000a001"));
    private static final UUID INSTRUCTOR = UUID.fromString("00000000-0000-0000-0000-00000000b001");
    private static final int WEEKS = 4;

    private record Template(
            ActivityId id,
            String name,
            String description,
            int defaultCapacity,
            Duration duration,
            DayOfWeek day,
            LocalTime time) {}

    private static final List<Template> TEMPLATES =
            List.of(
                    template(1, "Ioga Vinyasa", "Flux dinàmic de postures.", 6, 75, DayOfWeek.MONDAY, 19, 0),
                    template(2, "Breathwork", "Sessió de respiració conscient.", 8, 60, DayOfWeek.TUESDAY, 10, 0),
                    template(3, "Moviment lliure", "Exploració del moviment sense guió.", 8, 60, DayOfWeek.WEDNESDAY, 19, 0),
                    template(1, "Ioga Vinyasa", "Flux dinàmic de postures.", 6, 75, DayOfWeek.THURSDAY, 19, 0),
                    template(4, "Taller de meditació", "Taller pràctic de mindfulness.", 5, 120, DayOfWeek.SATURDAY, 11, 0));

    private final ActivityRepository activities;
    private final ScheduleSessionService scheduleSession;
    private final Clock clock;

    DemoDataSeeder(ActivityRepository activities, ScheduleSessionService scheduleSession, Clock clock) {
        this.activities = activities;
        this.scheduleSession = scheduleSession;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (activities.findById(TEMPLATES.getFirst().id()).isPresent()) {
            return; // already seeded
        }
        TEMPLATES.stream()
                .map(t -> new Activity(t.id(), INSTRUCTOR, t.name(), t.description(), t.defaultCapacity(), t.duration()))
                .distinct()
                .forEach(activities::save);

        var now = clock.instant();
        LocalDate firstMonday =
                LocalDate.now(clock.withZone(VENUE_ZONE)).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        for (int week = 0; week < WEEKS; week++) {
            for (Template t : TEMPLATES) {
                var startsAt =
                        ZonedDateTime.of(
                                        firstMonday.plusWeeks(week).with(TemporalAdjusters.nextOrSame(t.day())),
                                        t.time(),
                                        VENUE_ZONE)
                                .toInstant();
                if (startsAt.isAfter(now)) {
                    scheduleSession.schedule(
                            new ScheduleSessionCommand(t.id(), SALA_Q, INSTRUCTOR, startsAt, null));
                }
            }
        }
    }

    private static Template template(
            int number,
            String name,
            String description,
            int capacity,
            int minutes,
            DayOfWeek day,
            int hour,
            int minute) {
        var id = new ActivityId(UUID.fromString("00000000-0000-0000-0000-00000000c00" + number));
        return new Template(id, name, description, capacity, Duration.ofMinutes(minutes), day, LocalTime.of(hour, minute));
    }
}
