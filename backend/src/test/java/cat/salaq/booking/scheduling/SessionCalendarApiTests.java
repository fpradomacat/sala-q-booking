package cat.salaq.booking.scheduling;

import cat.salaq.booking.IntegrationTest;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import cat.salaq.booking.TestcontainersConfiguration;
import cat.salaq.booking.identity.UserDirectory;
import cat.salaq.booking.scheduling.application.ActivityRepository;
import cat.salaq.booking.scheduling.application.ScheduleSessionCommand;
import cat.salaq.booking.scheduling.application.ScheduleSessionService;
import cat.salaq.booking.scheduling.domain.Activity;
import cat.salaq.booking.scheduling.domain.ActivityId;
import cat.salaq.booking.scheduling.domain.RoomId;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * End-to-end through HTTP, use cases and a real PostgreSQL (Testcontainers).
 * Each test rolls back, so they do not affect one another.
 */
@IntegrationTest
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class SessionCalendarApiTests {

    /** The room seeded by migration V2. */
    private static final RoomId SALA_Q = new RoomId(UUID.fromString("00000000-0000-0000-0000-00000000a001"));

    @MockitoBean UserDirectory userDirectory;

    @Autowired MockMvc mockMvc;
    @Autowired ActivityRepository activities;
    @Autowired ScheduleSessionService scheduleSession;

    @BeforeEach
    void anyoneCanLeadSessions() {
        when(userDirectory.canLeadSessions(any())).thenReturn(true);
    }

    private final Instant start =
            Instant.now().truncatedTo(ChronoUnit.HOURS).plus(Duration.ofDays(3));

    @Test
    void listsScheduledSessionsInTheRequestedRange() throws Exception {
        var yoga = activityNamed("Vinyasa Yoga");
        scheduleSession.schedule(
                new ScheduleSessionCommand(yoga.id(), SALA_Q, UUID.randomUUID(), start, 5));

        mockMvc.perform(get("/api/sessions").param("from", start.minusSeconds(60).toString())
                        .param("to", start.plus(Duration.ofDays(1)).toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].activityName").value("Vinyasa Yoga"))
                .andExpect(jsonPath("$[0].capacity").value(5))
                .andExpect(jsonPath("$[0].status").value("SCHEDULED"))
                .andExpect(jsonPath("$[0].startsAt").value(start.toString()));
    }

    @Test
    void doesNotListSessionsOutsideTheRange() throws Exception {
        var yoga = activityNamed("Vinyasa Yoga");
        scheduleSession.schedule(
                new ScheduleSessionCommand(yoga.id(), SALA_Q, UUID.randomUUID(), start, null));

        mockMvc.perform(get("/api/sessions").param("from", start.plus(Duration.ofDays(1)).toString())
                        .param("to", start.plus(Duration.ofDays(2)).toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void answers422WhenTheRangeIsInverted() throws Exception {
        mockMvc.perform(get("/api/sessions").param("from", start.plusSeconds(60).toString())
                        .param("to", start.toString()))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.title").value("Business rule violated"));
    }

    @Test
    void answers400WhenAParameterIsMissing() throws Exception {
        mockMvc.perform(get("/api/sessions").param("from", start.toString()))
                .andExpect(status().isBadRequest());
    }

    private Activity activityNamed(String name) {
        var activity = new Activity(ActivityId.newId(), java.util.UUID.randomUUID(), name, "", 6, Duration.ofMinutes(75));
        activities.save(activity);
        return activity;
    }
}
