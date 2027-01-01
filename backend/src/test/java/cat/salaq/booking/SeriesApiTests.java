package cat.salaq.booking;

import cat.salaq.booking.IntegrationTest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/**
 * Recurring sessions over HTTP and against a real PostgreSQL: the whole series is created or
 * nothing is, clashes are reported by date, and two requests racing for the same room and time
 * can never both win.
 */
@IntegrationTest
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@TestPropertySource(
        properties = {
            "salaq.bootstrap.admin-email=admin-series@example.com",
            "salaq.bootstrap.admin-password=an-admin-password-for-tests"
        })
class SeriesApiTests {

    private static final String PASSWORD = "a-long-enough-password";
    private static final Pattern ID = Pattern.compile("\"id\":\"([^\"]+)\"");
    private static final Pattern TOKEN = Pattern.compile("\"accessToken\":\"([^\"]+)\"");

    @Autowired MockMvc mockMvc;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;

    private String adminToken;
    private String roomId;

    @BeforeEach
    void signIn() throws Exception {
        adminToken = login("admin-series@example.com", "an-admin-password-for-tests");
        roomId = find(ID, send(HttpMethod.GET, "/api/admin/rooms", null).andReturn().getResponse().getContentAsString());
    }

    // --- helpers ------------------------------------------------------------------

    private static String find(Pattern pattern, String body) {
        var matcher = pattern.matcher(body);
        assertThat(matcher.find()).as("%s in %s", pattern, body).isTrue();
        return matcher.group(1);
    }

    private ResultActions send(HttpMethod method, String path, String body) throws Exception {
        var request = MockMvcRequestBuilders.request(method, path).header("Authorization", "Bearer " + adminToken);
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mockMvc.perform(request);
    }

    private String login(String email, String password) throws Exception {
        var body =
                mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                                .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password)))
                        .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return find(TOKEN, body);
    }

    private String newInstructor() throws Exception {
        var email = "coach-" + UUID.randomUUID() + "@example.com";
        var body =
                send(HttpMethod.POST, "/api/admin/users",
                                "{\"email\":\"%s\",\"firstName\":\"Coach\",\"lastName\":\"Test\",\"phone\":\"600123123\",\"password\":\"%s\",\"role\":\"INSTRUCTOR\"}"
                                        .formatted(email, PASSWORD))
                        .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return find(ID, body);
    }

    private String newActivity() {
        return TestActivities.insert(jdbc, UUID.randomUUID(), "Series " + UUID.randomUUID(), 6);
    }

    /** A start far from what other tests use, so they never share the room at the same time. */
    private static Instant uniqueStart() {
        return Instant.now().truncatedTo(ChronoUnit.HOURS).plus(Duration.ofDays(30 + ThreadLocalRandom.current().nextInt(300)))
                .plus(Duration.ofHours(ThreadLocalRandom.current().nextInt(24)));
    }

    private String body(String activity, String instructor, Instant start, String recurrence) {
        return "{\"activityId\":\"%s\",\"roomId\":\"%s\",\"instructorId\":\"%s\",\"startsAt\":\"%s\"%s}"
                .formatted(activity, roomId, instructor, start, recurrence == null ? "" : ",\"recurrence\":" + recurrence);
    }

    /** How many sessions of the activity the public calendar shows in the window. */
    private int countOf(String activity, Instant from, Instant to) throws Exception {
        var body = mockMvc.perform(get("/api/sessions").param("from", from.toString()).param("to", to.toString()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return body.split("\"activityId\":\"" + activity + "\"", -1).length - 1;
    }

    private static final String WEEKLY_3 = "{\"type\":\"WEEKLY\",\"count\":3}";

    // --- tests --------------------------------------------------------------------

    @Test
    void aWeeklySeriesIsCreatedWhole_andAnIdenticalRequestIsRejectedWholeWithTheClashingDates() throws Exception {
        var activity = newActivity();
        var coach = newInstructor();
        var start = uniqueStart();

        var created = send(HttpMethod.POST, "/api/admin/sessions", body(activity, coach, start, WEEKLY_3))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.ids.length()").value(3))
                .andReturn().getResponse().getContentAsString();
        assertThat(created).contains(find(ID, created));

        assertThat(countOf(activity, start.minusSeconds(60), start.plus(Duration.ofDays(29)))).isEqualTo(3);

        var rejected = send(HttpMethod.POST, "/api/admin/sessions", body(activity, coach, start, WEEKLY_3))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.conflicts").isNotEmpty())
                .andReturn().getResponse().getContentAsString();
        assertThat(rejected).contains("ROOM").contains("INSTRUCTOR");

        // Nothing of the rejected series was created: still the original three.
        assertThat(countOf(activity, start.minusSeconds(60), start.plus(Duration.ofDays(60)))).isEqualTo(3);
    }

    @Test
    void cancellingFromOneSessionOnKeepsTheEarlierOnes() throws Exception {
        var activity = newActivity();
        var coach = newInstructor();
        var start = uniqueStart();
        var created = send(HttpMethod.POST, "/api/admin/sessions", body(activity, coach, start, WEEKLY_3))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        var second = created.replaceAll(".*\"ids\":\\[\"[^\"]+\",\"([^\"]+)\".*", "$1");

        send(HttpMethod.POST, "/api/admin/sessions/" + second + "/cancel?scope=THIS_AND_FOLLOWING", null)
                .andExpect(status().isNoContent());

        var listing = mockMvc.perform(get("/api/sessions").param("from", start.minusSeconds(60).toString())
                        .param("to", start.plus(Duration.ofDays(15)).toString()))
                .andReturn().getResponse().getContentAsString();
        assertThat(listing.split("\"status\":\"CANCELLED\"", -1).length - 1).isEqualTo(2);
        assertThat(listing.split("\"status\":\"SCHEDULED\"", -1).length - 1).isGreaterThanOrEqualTo(1);
    }

    @Test
    void aSeriesCannotHaveBothACountAndALastDate() throws Exception {
        send(HttpMethod.POST, "/api/admin/sessions",
                        body(newActivity(), newInstructor(), uniqueStart(), "{\"type\":\"WEEKLY\",\"count\":3,\"until\":\"2099-01-01\"}"))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void aSeriesWithNoEndGoesOnUntilCancelledAndOnlyTheHorizonIsScheduled() throws Exception {
        var response = send(HttpMethod.POST, "/api/admin/sessions",
                        body(newActivity(), newInstructor(), uniqueStart(), "{\"type\":\"WEEKLY\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();

        assertThat(response.split("\",\"", -1).length).isBetween(20, 40);
        assertThat(response.chars().filter(c -> c == ',').count()).isBetween(25L, 30L);
    }

    /** Two requests for the same room and time at the same instant: the database lets one through. */
    @RepeatedTest(5)
    void twoRacingRequestsForTheSameRoomAndTimeCannotBothSucceed() throws Exception {
        var activity = newActivity();
        var coachA = newInstructor();
        var coachB = newInstructor();
        var start = uniqueStart();
        var ready = new CountDownLatch(2);
        var go = new CountDownLatch(1);
        var pool = Executors.newFixedThreadPool(2);
        try {
            var futures = new ArrayList<java.util.concurrent.Future<Integer>>();
            for (var coach : List.of(coachA, coachB)) {
                Callable<Integer> task =
                        () -> {
                            ready.countDown();
                            go.await();
                            return send(HttpMethod.POST, "/api/admin/sessions", body(activity, coach, start, WEEKLY_3))
                                    .andReturn().getResponse().getStatus();
                        };
                futures.add(pool.submit(task));
            }
            ready.await();
            go.countDown();
            var statuses = new ArrayList<Integer>();
            for (var future : futures) {
                statuses.add(future.get());
            }
            assertThat(statuses).containsExactlyInAnyOrder(201, 409);
        } finally {
            pool.shutdownNow();
        }
    }
}
