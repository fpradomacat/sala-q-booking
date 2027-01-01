package cat.salaq.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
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

/**
 * Running a session: who is in it, putting people in above its capacity, and changing the
 * capacity. Crosses identity, scheduling and booking.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, SessionManagementApiTests.RecordingMail.class})
@TestPropertySource(
        properties = {
            "salaq.bootstrap.admin-email=admin-manage@example.com",
            "salaq.bootstrap.admin-password=an-admin-password-for-tests"
        })
class SessionManagementApiTests {

    private static final String PASSWORD = "a-long-enough-password";
    private static final Pattern ID = Pattern.compile("\"id\":\"([^\"]+)\"");
    private static final Pattern TOKEN = Pattern.compile("\"accessToken\":\"([^\"]+)\"");

    /** Stands in for the mail server: remembers what would have been sent. */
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
    void signInAsAdmin() throws Exception {
        adminToken = login("admin-manage@example.com", "an-admin-password-for-tests");
        roomId = find(ID, call(HttpMethod.GET, "/api/admin/rooms", adminToken, null).andReturn().getResponse().getContentAsString());
    }

    // --- helpers ------------------------------------------------------------------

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

    private static String find(Pattern pattern, String body) {
        var matcher = pattern.matcher(body);
        assertThat(matcher.find()).as("%s in %s", pattern, body).isTrue();
        return matcher.group(1);
    }

    private String login(String email, String password) throws Exception {
        var body =
                mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                                .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password)))
                        .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return find(TOKEN, body);
    }

    private Person newPerson(String role) throws Exception {
        var email = "person-" + UUID.randomUUID() + "@example.com";
        var body =
                mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                                .content("{\"email\":\"%s\",\"firstName\":\"Person\",\"lastName\":\"Name\",\"phone\":\"600123123\",\"password\":\"%s\",\"acceptsPrivacyPolicy\":true}".formatted(email, PASSWORD)))
                        .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        var id = find(ID, body);
        jdbc.update("update app_user set email_verified = true where email = ?", email);
        if (!role.equals("CLIENT")) {
            call(HttpMethod.PUT, "/api/admin/users/" + id + "/role", adminToken, "{\"role\":\"" + role + "\"}")
                    .andExpect(status().isNoContent());
        }
        return new Person(id, email, login(email, PASSWORD)); // log in after the role change
    }

    private String schedule(Person instructor, int capacity) throws Exception {
        var start = Instant.now().truncatedTo(ChronoUnit.HOURS).plus(Duration.ofDays(4));
        var activity =
                call(HttpMethod.POST, "/api/admin/activities", adminToken,
                                "{\"name\":\"M %s\",\"defaultCapacity\":%d,\"durationMinutes\":60}".formatted(UUID.randomUUID(), capacity))
                        .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        var session =
                call(HttpMethod.POST, "/api/admin/sessions", adminToken,
                                "{\"activityId\":\"%s\",\"roomId\":\"%s\",\"instructorId\":\"%s\",\"startsAt\":\"%s\"}"
                                        .formatted(find(ID, activity), roomId, instructor.id(), start))
                        .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return find(ID, session);
    }

    private void book(String sessionId, Person person) throws Exception {
        call(HttpMethod.POST, "/api/sessions/" + sessionId + "/bookings", person.token(), null).andExpect(status().isCreated());
    }

    // --- the roster -----------------------------------------------------------------

    @Test
    void theRosterIsForAdminsAndTheSessionsOwnInstructorOnly() throws Exception {
        var instructor = newPerson("INSTRUCTOR");
        var otherInstructor = newPerson("INSTRUCTOR");
        var client = newPerson("CLIENT");
        var sessionId = schedule(instructor, 3);
        book(sessionId, client);
        var path = "/api/sessions/" + sessionId + "/roster";

        call(HttpMethod.GET, path, null, null).andExpect(status().isUnauthorized());
        call(HttpMethod.GET, path, client.token(), null).andExpect(status().isForbidden());
        call(HttpMethod.GET, path, otherInstructor.token(), null).andExpect(status().isForbidden());
        call(HttpMethod.GET, path, adminToken, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entries[0].displayName").value("Person Name"))
                .andExpect(jsonPath("$.entries[0].email").value(client.email()))
                .andExpect(jsonPath("$.entries[0].status").value("CONFIRMED"));
        // The instructor sees who is coming, but not their e-mail address.
        call(HttpMethod.GET, path, instructor.token(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entries[0].displayName").value("Person Name"))
                .andExpect(jsonPath("$.entries[0].email").doesNotExist());
    }

    @Test
    void theRosterOfAnUnknownSessionIsNotFound() throws Exception {
        call(HttpMethod.GET, "/api/sessions/" + UUID.randomUUID() + "/roster", adminToken, null).andExpect(status().isNotFound());
    }

    @Test
    void aSingleSessionCanBeReadWithoutSigningIn() throws Exception {
        var sessionId = schedule(newPerson("INSTRUCTOR"), 3);

        call(HttpMethod.GET, "/api/sessions/" + sessionId, null, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.capacity").value(3));
        call(HttpMethod.GET, "/api/sessions/" + UUID.randomUUID(), null, null).andExpect(status().isNotFound());
    }

    // --- enrolling ---------------------------------------------------------------------

    @Test
    void anAdminCanEnrolSomeoneInAFullSessionUpToTheRoomMaximum() throws Exception {
        var sessionId = schedule(newPerson("INSTRUCTOR"), 1);
        book(sessionId, newPerson("CLIENT"));
        var extra = newPerson("CLIENT");

        call(HttpMethod.POST, "/api/admin/sessions/" + sessionId + "/bookings", adminToken, "{\"clientId\":\"" + extra.id() + "\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
        call(HttpMethod.POST, "/api/admin/sessions/" + sessionId + "/bookings", adminToken, "{\"clientId\":\"" + extra.id() + "\"}")
                .andExpect(status().isConflict());
        call(HttpMethod.POST, "/api/admin/sessions/" + sessionId + "/bookings", adminToken, "{\"clientId\":\"" + UUID.randomUUID() + "\"}")
                .andExpect(status().isNotFound());
    }

    @Test
    void theRoomMaximumStopsEvenAnAdmin() throws Exception {
        var sessionId = schedule(newPerson("INSTRUCTOR"), 1);
        for (int i = 0; i < 8; i++) {
            var person = newPerson("CLIENT");
            call(HttpMethod.POST, "/api/admin/sessions/" + sessionId + "/bookings", adminToken, "{\"clientId\":\"" + person.id() + "\"}")
                    .andExpect(status().isCreated());
        }

        call(HttpMethod.POST, "/api/admin/sessions/" + sessionId + "/bookings", adminToken, "{\"clientId\":\"" + newPerson("CLIENT").id() + "\"}")
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void enrollingForSomeoneElseIsForAdminsOnly() throws Exception {
        var instructor = newPerson("INSTRUCTOR");
        var sessionId = schedule(instructor, 3);
        var body = "{\"clientId\":\"" + newPerson("CLIENT").id() + "\"}";
        var path = "/api/admin/sessions/" + sessionId + "/bookings";

        call(HttpMethod.POST, path, null, body).andExpect(status().isUnauthorized());
        call(HttpMethod.POST, path, instructor.token(), body).andExpect(status().isForbidden());
        call(HttpMethod.POST, path, newPerson("CLIENT").token(), body).andExpect(status().isForbidden());
    }

    // --- capacity ----------------------------------------------------------------------

    @Test
    void capacityCannotGoBelowTheConfirmedPeopleAndTheRefusalChangesNothing() throws Exception {
        var instructor = newPerson("INSTRUCTOR");
        var sessionId = schedule(instructor, 3);
        book(sessionId, newPerson("CLIENT"));
        book(sessionId, newPerson("CLIENT"));

        call(HttpMethod.PUT, "/api/sessions/" + sessionId + "/capacity", adminToken, "{\"capacity\":1}")
                .andExpect(status().isUnprocessableEntity());

        // Scheduling's own change was undone together with booking's refusal.
        call(HttpMethod.GET, "/api/sessions/" + sessionId, null, null).andExpect(jsonPath("$.capacity").value(3));
        call(HttpMethod.PUT, "/api/sessions/" + sessionId + "/capacity", adminToken, "{\"capacity\":2}")
                .andExpect(status().isNoContent());
        call(HttpMethod.GET, "/api/sessions/" + sessionId, null, null).andExpect(jsonPath("$.capacity").value(2));
    }

    @Test
    void moreCapacityPromotesThePeopleWaiting() throws Exception {
        var sessionId = schedule(newPerson("INSTRUCTOR"), 1);
        book(sessionId, newPerson("CLIENT"));
        book(sessionId, newPerson("CLIENT")); // waiting

        call(HttpMethod.PUT, "/api/sessions/" + sessionId + "/capacity", adminToken, "{\"capacity\":2}")
                .andExpect(status().isNoContent());

        call(HttpMethod.GET, "/api/sessions/" + sessionId + "/roster", adminToken, null)
                .andExpect(jsonPath("$.capacity").value(2))
                .andExpect(jsonPath("$.entries[1].status").value("CONFIRMED"));
    }

    @Test
    void onlyAdminsAndTheOwnInstructorMayChangeTheCapacity() throws Exception {
        var instructor = newPerson("INSTRUCTOR");
        var sessionId = schedule(instructor, 3);
        var path = "/api/sessions/" + sessionId + "/capacity";

        call(HttpMethod.PUT, path, null, "{\"capacity\":4}").andExpect(status().isUnauthorized());
        call(HttpMethod.PUT, path, newPerson("CLIENT").token(), "{\"capacity\":4}").andExpect(status().isForbidden());
        call(HttpMethod.PUT, path, newPerson("INSTRUCTOR").token(), "{\"capacity\":4}").andExpect(status().isForbidden());
        call(HttpMethod.PUT, path, instructor.token(), "{\"capacity\":4}").andExpect(status().isNoContent());
    }

    @Test
    void capacityAboveTheRoomOrBelowOneIsRefused() throws Exception {
        var sessionId = schedule(newPerson("INSTRUCTOR"), 3);
        var path = "/api/sessions/" + sessionId + "/capacity";

        call(HttpMethod.PUT, path, adminToken, "{\"capacity\":9}").andExpect(status().isUnprocessableEntity());
        call(HttpMethod.PUT, path, adminToken, "{\"capacity\":0}").andExpect(status().isBadRequest());
    }

    @Test
    void aPersonNoLongerAnInstructorLosesTheirRightsOverTheirOldSessions() throws Exception {
        var instructor = newPerson("INSTRUCTOR");
        var sessionId = schedule(instructor, 3);
        call(HttpMethod.GET, "/api/sessions/" + sessionId + "/roster", instructor.token(), null).andExpect(status().isOk());

        call(HttpMethod.PUT, "/api/admin/users/" + instructor.id() + "/role", adminToken, "{\"role\":\"CLIENT\"}")
                .andExpect(status().isNoContent());
        var demoted = login(instructor.email(), PASSWORD); // a fresh token carries the new role

        call(HttpMethod.GET, "/api/sessions/" + sessionId + "/roster", demoted, null).andExpect(status().isForbidden());
        call(HttpMethod.PUT, "/api/sessions/" + sessionId + "/capacity", demoted, "{\"capacity\":4}").andExpect(status().isForbidden());
    }

    @Test
    void enrolledAndRemovedPeopleReceiveAnEmailAfterTheChangeCommitted() throws Exception {
        var sessionId = schedule(newPerson("INSTRUCTOR"), 3);
        var person = newPerson("CLIENT");

        var body =
                call(HttpMethod.POST, "/api/admin/sessions/" + sessionId + "/bookings", adminToken, "{\"clientId\":\"" + person.id() + "\"}")
                        .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();

        org.awaitility.Awaitility.await().atMost(Duration.ofSeconds(10))
                .untilAsserted(() -> assertThat(RecordingMail.SENT).anyMatch(m -> m.to().equals(person.email()) && m.subject().contains("apuntat")));

        call(HttpMethod.DELETE, "/api/bookings/" + find(ID, body), adminToken, null).andExpect(status().isNoContent());
        org.awaitility.Awaitility.await().atMost(Duration.ofSeconds(10))
                .untilAsserted(() -> assertThat(RecordingMail.SENT).anyMatch(m -> m.to().equals(person.email()) && m.subject().contains("cancel")));
    }

    @Test
    void aRefusedChangeSendsNothing() throws Exception {
        var sessionId = schedule(newPerson("INSTRUCTOR"), 8);
        var person = newPerson("CLIENT");
        book(sessionId, person);
        Thread.sleep(500); // the booking's own confirmation e-mail goes out on another thread
        var before = RecordingMail.SENT.size();

        // Book again: refused (already booked), so nobody is notified of anything.
        call(HttpMethod.POST, "/api/sessions/" + sessionId + "/bookings", person.token(), null).andExpect(status().isConflict());
        Thread.sleep(500);

        assertThat(RecordingMail.SENT).hasSize(before);
    }
}
