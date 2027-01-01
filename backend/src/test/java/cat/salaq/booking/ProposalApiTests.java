package cat.salaq.booking;

import cat.salaq.booking.IntegrationTest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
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

/** Instructors propose, an administrator decides; proposals stay out of the public calendar. */
@IntegrationTest
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, ProposalApiTests.RecordingMail.class})
@TestPropertySource(
        properties = {
            "salaq.bootstrap.admin-email=admin-proposals@example.com",
            "salaq.bootstrap.admin-password=an-admin-password-for-tests"
        })
class ProposalApiTests {

    private static final String PASSWORD = "a-long-enough-password";
    private static final Pattern ID = Pattern.compile("\"id\":\"([^\"]+)\"");
    private static final Pattern TOKEN = Pattern.compile("\"accessToken\":\"([^\"]+)\"");

    @org.springframework.boot.test.context.TestConfiguration
    static class RecordingMail {
        static final java.util.List<cat.salaq.booking.notifications.application.Email> SENT =
                new java.util.concurrent.CopyOnWriteArrayList<>();

        @org.springframework.context.annotation.Bean
        @org.springframework.context.annotation.Primary
        cat.salaq.booking.notifications.application.EmailGateway recordingGateway() {
            return SENT::add;
        }
    }

    @Autowired MockMvc mockMvc;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;

    private String adminToken;
    private String roomId;

    private record Person(String id, String email, String token) {}

    @BeforeEach
    void signIn() throws Exception {
        adminToken = login("admin-proposals@example.com", "an-admin-password-for-tests");
        roomId = find(ID, call(HttpMethod.GET, "/api/admin/rooms", adminToken, null).andReturn().getResponse().getContentAsString());
    }

    // --- helpers ------------------------------------------------------------------

    private static String find(Pattern pattern, String body) {
        var matcher = pattern.matcher(body);
        assertThat(matcher.find()).as("%s in %s", pattern, body).isTrue();
        return matcher.group(1);
    }

    private ResultActions call(HttpMethod method, String path, String token, String body) throws Exception {
        var request = MockMvcRequestBuilders.request(method, path);
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mockMvc.perform(request);
    }

    private String login(String email, String password) throws Exception {
        var body = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return find(TOKEN, body);
    }

    private Person newPerson(String role) throws Exception {
        var email = role.toLowerCase() + "-" + UUID.randomUUID() + "@example.com";
        var body = call(HttpMethod.POST, "/api/admin/users", adminToken,
                        "{\"email\":\"%s\",\"firstName\":\"Pat\",\"lastName\":\"Test\",\"phone\":\"600123123\",\"password\":\"%s\",\"role\":\"%s\"}"
                                .formatted(email, PASSWORD, role))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return new Person(find(ID, body), email, login(email, PASSWORD));
    }

    private String newActivity(Person owner) {
        return TestActivities.insert(jdbc, owner.id(), "Prop " + UUID.randomUUID(), 6);
    }

    private static Instant slot() {
        return TestSlots.inDays(200);
    }

    private String proposal(String activity, Instant start, int capacity, String recurrence) {
        return "{\"activityId\":\"%s\",\"roomId\":\"%s\",\"startsAt\":\"%s\",\"capacity\":%d%s}"
                .formatted(activity, roomId, start, capacity, recurrence == null ? "" : ",\"recurrence\":" + recurrence);
    }

    private String propose(Person instructor, String activity, Instant start, int capacity, String recurrence) throws Exception {
        var body = call(HttpMethod.POST, "/api/instructor/proposals", instructor.token(), proposal(activity, start, capacity, recurrence))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return find(ID, body);
    }

    private String publicListing(Instant from, Instant to) throws Exception {
        return mockMvc.perform(get("/api/sessions").param("from", from.toString()).param("to", to.toString()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    // --- tests --------------------------------------------------------------------

    @Test
    void onlyInstructorsPropose_andTheRoutesAreNotPublic() throws Exception {
        var client = newPerson("CLIENT");
        var body = proposal(newActivity(client), slot(), 4, null);

        call(HttpMethod.POST, "/api/instructor/proposals", null, body).andExpect(status().isUnauthorized());
        call(HttpMethod.POST, "/api/instructor/proposals", client.token(), body).andExpect(status().isForbidden());
        call(HttpMethod.GET, "/api/instructor/proposals", client.token(), null).andExpect(status().isForbidden());
        call(HttpMethod.GET, "/api/admin/proposals", null, null).andExpect(status().isUnauthorized());
        call(HttpMethod.GET, "/api/admin/proposals", client.token(), null).andExpect(status().isForbidden());
        call(HttpMethod.POST, "/api/admin/proposals/" + UUID.randomUUID() + "/confirm", client.token(), null)
                .andExpect(status().isForbidden());
    }

    @Test
    void aProposalIsPendingNotPublicAndTheAdministratorsAreTold() throws Exception {
        var coach = newPerson("INSTRUCTOR");
        var activity = newActivity(coach);
        var start = slot();

        var id = propose(coach, activity, start, 3, "{\"type\":\"WEEKLY\",\"count\":2}");

        assertThat(publicListing(start.minusSeconds(60), start.plus(Duration.ofDays(10)))).doesNotContain(activity);
        call(HttpMethod.GET, "/api/sessions/" + id, null, null).andExpect(status().isNotFound());
        call(HttpMethod.GET, "/api/instructor/proposals", coach.token(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.activityName && @.status=='PENDING_APPROVAL')].capacity").value(org.hamcrest.Matchers.hasItems(3, 3)));
        call(HttpMethod.GET, "/api/admin/proposals", adminToken, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.instructorId=='" + coach.id() + "')].instructorName").isNotEmpty());
        await().untilAsserted(() -> assertThat(RecordingMail.SENT).anyMatch(m ->
                m.to().equals("admin-proposals@example.com") && m.body().contains("decidit la persona instructora")));
    }

    @Test
    void aPendingProposalBlocksItsSlot_andRejectingWithAReasonFreesItAndTellsTheInstructor() throws Exception {
        var coach = newPerson("INSTRUCTOR");
        var rival = newPerson("INSTRUCTOR");
        var activity = newActivity(coach);
        var rivalActivity = newActivity(rival);
        var start = slot();
        var id = propose(coach, activity, start, 4, null);

        call(HttpMethod.POST, "/api/instructor/proposals", rival.token(), proposal(rivalActivity, start, 4, null))
                .andExpect(status().isConflict());

        call(HttpMethod.POST, "/api/admin/proposals/" + id + "/reject", adminToken, "{\"reason\":\"  \"}")
                .andExpect(status().isBadRequest());
        call(HttpMethod.POST, "/api/admin/proposals/" + id + "/reject", adminToken, "{\"reason\":\"Sala en obres\"}")
                .andExpect(status().isNoContent());

        await().untilAsserted(() -> assertThat(RecordingMail.SENT).anyMatch(m ->
                m.to().equals(coach.email()) && m.subject().contains("rebutjada") && m.body().contains("Sala en obres")));
        call(HttpMethod.GET, "/api/instructor/proposals", coach.token(), null)
                .andExpect(jsonPath("$[0].status").value("REJECTED"))
                .andExpect(jsonPath("$[0].rejectionReason").value("Sala en obres"));
        propose(rival, rivalActivity, start, 4, null); // the slot is free again
    }

    @Test
    void confirmingPublishesTheWholeSeriesAndMakesItBookable() throws Exception {
        var coach = newPerson("INSTRUCTOR");
        var client = newPerson("CLIENT");
        var activity = newActivity(coach);
        var start = slot();
        var first = propose(coach, activity, start, 2, "{\"type\":\"WEEKLY\",\"count\":3}");

        call(HttpMethod.POST, "/api/admin/proposals/" + first + "/confirm", adminToken, null).andExpect(status().isNoContent());

        var listing = publicListing(start.minusSeconds(60), start.plus(Duration.ofDays(20)));
        assertThat(listing.split("\"activityId\":\"" + activity + "\"", -1).length - 1).isEqualTo(3);
        call(HttpMethod.POST, "/api/sessions/" + first + "/bookings", client.token(), null).andExpect(status().isCreated());
        call(HttpMethod.GET, "/api/admin/proposals", adminToken, null)
                .andExpect(jsonPath("$[?(@.instructorId=='" + coach.id() + "')]").isEmpty());
        await().untilAsserted(() -> assertThat(RecordingMail.SENT).anyMatch(m ->
                m.to().equals(coach.email()) && m.subject().contains("confirmada")));
        call(HttpMethod.POST, "/api/admin/proposals/" + first + "/confirm", adminToken, null).andExpect(status().isUnprocessableEntity());
    }

    @Test
    void anInstructorProposesOnlyTheirOwnActivities() throws Exception {
        var coach = newPerson("INSTRUCTOR");
        var other = newPerson("INSTRUCTOR");

        call(HttpMethod.POST, "/api/instructor/proposals", coach.token(), proposal(newActivity(other), slot(), 4, null))
                .andExpect(status().isForbidden());
    }

    @Test
    void anInstructorCanWithdrawTheirOwnProposalButNotSomeoneElses() throws Exception {
        var coach = newPerson("INSTRUCTOR");
        var other = newPerson("INSTRUCTOR");
        var id = propose(coach, newActivity(coach), slot(), 4, null);

        call(HttpMethod.POST, "/api/instructor/proposals/" + id + "/withdraw", other.token(), null).andExpect(status().isForbidden());
        call(HttpMethod.POST, "/api/instructor/proposals/" + id + "/withdraw", coach.token(), null).andExpect(status().isNoContent());
        call(HttpMethod.GET, "/api/instructor/proposals", coach.token(), null).andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void anInstructorTypesTheActivityNameAndNeverStatesTheRoom_andTheSeriesCanBeOpenEnded() throws Exception {
        var coach = newPerson("INSTRUCTOR");
        var name = "Typed " + UUID.randomUUID();
        var start = slot();
        var body = "{\"activityName\":\"%s\",\"durationMinutes\":60,\"startsAt\":\"%s\",\"capacity\":5,\"recurrence\":{\"type\":\"WEEKLY\"}}"
                .formatted(name, start);

        var id = find(ID, call(HttpMethod.POST, "/api/instructor/proposals", coach.token(), body)
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());

        var pending = call(HttpMethod.GET, "/api/admin/proposals", adminToken, null).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(pending).contains("\"activityName\":\"" + name + "\"").contains("\"repeats\":\"WEEKLY\"").contains("\"openEnded\":true");
        call(HttpMethod.POST, "/api/admin/proposals/" + id + "/confirm", adminToken, null).andExpect(status().isNoContent());
        assertThat(publicListing(start.minusSeconds(60), start.plusSeconds(3600))).contains(name);
    }

    @Test
    void anActivityNameIsRequiredWhenThereIsNoActivityId() throws Exception {
        var coach = newPerson("INSTRUCTOR");

        call(HttpMethod.POST, "/api/instructor/proposals", coach.token(),
                        "{\"startsAt\":\"%s\",\"durationMinutes\":60}".formatted(slot()))
                .andExpect(status().is4xxClientError());
    }
}
