package cat.salaq.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/**
 * Who may do what: the admin endpoints answer 401 without a token, 403 to clients
 * and instructors, and work for admins. Also walks the whole admin flow over HTTP.
 *
 * <p>Lives in the root test package because it crosses the identity and scheduling modules.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@TestPropertySource(
        properties = {
            "salaq.bootstrap.admin-email=admin-it@example.com",
            "salaq.bootstrap.admin-password=an-admin-password-for-tests"
        })
class AdminApiTests {

    private static final String PASSWORD = "a-long-enough-password";
    private static final Pattern ID = Pattern.compile("\"id\":\"([^\"]+)\"");
    private static final Pattern TOKEN = Pattern.compile("\"accessToken\":\"([^\"]+)\"");

    @Autowired MockMvc mockMvc;

    private String adminToken;
    private final Instant start = Instant.now().truncatedTo(ChronoUnit.HOURS).plus(Duration.ofDays(5));

    @BeforeEach
    void signInAsAdmin() throws Exception {
        adminToken = login("admin-it@example.com", "an-admin-password-for-tests");
    }

    // --- helpers ---------------------------------------------------------------

    private static String json(String template, Object... args) {
        return template.formatted(args);
    }

    private String login(String email, String password) throws Exception {
        var body =
                mockMvc.perform(
                                post("/api/auth/login")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(json("{\"email\":\"%s\",\"password\":\"%s\"}", email, password)))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        return find(TOKEN, body);
    }

    /** Registers a new client and returns their user id and a token. */
    private record Person(String id, String email, String token) {}

    private Person registerClient() throws Exception {
        var email = "client-" + UUID.randomUUID() + "@example.com";
        var body =
                mockMvc.perform(
                                post("/api/auth/register")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                json(
                                                        "{\"email\":\"%s\",\"firstName\":\"Test\",\"lastName\":\"Test\",\"phone\":\"600123123\",\"password\":\"%s\",\"acceptsPrivacyPolicy\":true}",
                                                        email, PASSWORD)))
                        .andExpect(status().isCreated())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        return new Person(find(ID, body), email, login(email, PASSWORD));
    }

    private static String find(Pattern pattern, String body) {
        var matcher = pattern.matcher(body);
        assertThat(matcher.find()).as("pattern %s in %s", pattern, body).isTrue();
        return matcher.group(1);
    }

    private ResultActions send(HttpMethod method, String path, String token, String body) throws Exception {
        MockHttpServletRequestBuilder request = MockMvcRequestBuilders.request(method, path);
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mockMvc.perform(request);
    }

    private String createActivity(String name, int capacity) throws Exception {
        var body =
                send(HttpMethod.POST, "/api/admin/activities", adminToken,
                                json("{\"name\":\"%s\",\"description\":\"d\",\"defaultCapacity\":%d,\"durationMinutes\":75}", name, capacity))
                        .andExpect(status().isCreated())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        return find(ID, body);
    }

    private String saLaQId() throws Exception {
        var body =
                send(HttpMethod.GET, "/api/admin/rooms", adminToken, null)
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$[0].name").value("Sala Q"))
                        .andExpect(jsonPath("$[0].maxCapacity").value(8))
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        return find(ID, body);
    }

    private static String scheduleBody(String activityId, String roomId, String instructorId, Instant startsAt, Integer capacity) {
        return json(
                "{\"activityId\":\"%s\",\"roomId\":\"%s\",\"instructorId\":\"%s\",\"startsAt\":\"%s\"%s}",
                activityId, roomId, instructorId, startsAt, capacity == null ? "" : ",\"capacity\":" + capacity);
    }

    // --- access control -----------------------------------------------------------

    /** Every admin endpoint, as method, path and a body that would be valid for an admin. */
    private static String[][] adminEndpoints() {
        var anyId = UUID.randomUUID();
        return new String[][] {
            {"GET", "/api/admin/activities", null},
            {"POST", "/api/admin/activities", "{\"name\":\"X\",\"defaultCapacity\":4,\"durationMinutes\":60}"},
            {"PUT", "/api/admin/activities/" + anyId, "{\"name\":\"X\",\"defaultCapacity\":4,\"durationMinutes\":60}"},
            {"DELETE", "/api/admin/activities/" + anyId, null},
            {"GET", "/api/admin/rooms", null},
            {"POST", "/api/admin/sessions", "{}"},
            {"POST", "/api/admin/sessions/" + anyId + "/cancel", null},
            {"GET", "/api/admin/users", null},
            {"POST", "/api/admin/users", "{\"email\":\"x@example.com\",\"firstName\":\"X\",\"lastName\":\"Test\",\"phone\":\"600123123\",\"password\":\"a-long-enough-password\",\"role\":\"CLIENT\"}"},
            {"PUT", "/api/admin/users/" + anyId + "/role", "{\"role\":\"INSTRUCTOR\"}"},
        };
    }

    @Test
    void anonymousCallersGet401OnEveryAdminEndpoint() throws Exception {
        for (var endpoint : adminEndpoints()) {
            send(HttpMethod.valueOf(endpoint[0]), endpoint[1], null, endpoint[2])
                    .andExpect(status().isUnauthorized());
        }
    }

    @Test
    void clientsGet403OnEveryAdminEndpoint() throws Exception {
        var client = registerClient();

        for (var endpoint : adminEndpoints()) {
            send(HttpMethod.valueOf(endpoint[0]), endpoint[1], client.token(), endpoint[2])
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void instructorsGet403OnEveryAdminEndpoint() throws Exception {
        var person = registerClient();
        send(HttpMethod.PUT, "/api/admin/users/" + person.id() + "/role", adminToken, "{\"role\":\"INSTRUCTOR\"}")
                .andExpect(status().isNoContent());
        var instructorToken = login(person.email(), PASSWORD); // the new role travels in a fresh token

        for (var endpoint : adminEndpoints()) {
            send(HttpMethod.valueOf(endpoint[0]), endpoint[1], instructorToken, endpoint[2])
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void aTokenIssuedBeforeThePromotionStillCarriesTheOldRole() throws Exception {
        var person = registerClient();
        send(HttpMethod.PUT, "/api/admin/users/" + person.id() + "/role", adminToken, "{\"role\":\"ADMIN\"}")
                .andExpect(status().isNoContent());

        // Roles are read from the token, so the change applies at the next login.
        send(HttpMethod.GET, "/api/admin/rooms", person.token(), null).andExpect(status().isForbidden());
        send(HttpMethod.GET, "/api/admin/rooms", login(person.email(), PASSWORD), null).andExpect(status().isOk());
    }

    // --- the admin flow ----------------------------------------------------------

    @Test
    void anAdminCreatesAnActivityAndSchedulesAndCancelsASession() throws Exception {
        var instructor = registerClient();
        send(HttpMethod.PUT, "/api/admin/users/" + instructor.id() + "/role", adminToken, "{\"role\":\"INSTRUCTOR\"}")
                .andExpect(status().isNoContent());
        var activityId = createActivity("Flow " + UUID.randomUUID(), 6);

        var sessionBody =
                send(HttpMethod.POST, "/api/admin/sessions", adminToken,
                                scheduleBody(activityId, saLaQId(), instructor.id(), start, 4))
                        .andExpect(status().isCreated())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        var sessionId = find(ID, sessionBody);

        // It shows up in the public calendar, with the capacity that was asked for.
        var from = start.minusSeconds(60).toString();
        var to = start.plusSeconds(3600).toString();
        mockMvc.perform(get("/api/sessions").param("from", from).param("to", to))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id=='" + sessionId + "')].capacity").value(4))
                .andExpect(jsonPath("$[?(@.id=='" + sessionId + "')].status").value("SCHEDULED"));

        send(HttpMethod.POST, "/api/admin/sessions/" + sessionId + "/cancel", adminToken, null)
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/sessions").param("from", from).param("to", to))
                .andExpect(jsonPath("$[?(@.id=='" + sessionId + "')].status").value("CANCELLED"));

        send(HttpMethod.POST, "/api/admin/sessions/" + sessionId + "/cancel", adminToken, null)
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void anAdminSeesTheActivitiesAndCanFilterUsersByRole() throws Exception {
        var name = "Listed " + UUID.randomUUID();
        createActivity(name, 5);

        send(HttpMethod.GET, "/api/admin/activities", adminToken, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name=='" + name + "')].defaultCapacity").value(5));
        send(HttpMethod.GET, "/api/admin/users?role=ADMIN", adminToken, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.email=='admin-it@example.com')].role").value("ADMIN"))
                .andExpect(jsonPath("$[0].passwordHash").doesNotExist());
    }

    @Test
    void anAdminEditsDeletesAndSearches() throws Exception {
        var name = "Edit " + UUID.randomUUID();
        var id = createActivity(name, 5);

        send(HttpMethod.PUT, "/api/admin/activities/" + id, adminToken,
                        json("{\"name\":\"%s\",\"description\":\"new\",\"defaultCapacity\":6,\"durationMinutes\":45}", name + " v2"))
                .andExpect(status().isNoContent());
        send(HttpMethod.GET, "/api/admin/activities", adminToken, null)
                .andExpect(jsonPath("$[?(@.id=='" + id + "')].name").value(name + " v2"))
                .andExpect(jsonPath("$[?(@.id=='" + id + "')].durationMinutes").value(45));

        send(HttpMethod.DELETE, "/api/admin/activities/" + id, adminToken, null).andExpect(status().isNoContent());
        send(HttpMethod.DELETE, "/api/admin/activities/" + id, adminToken, null).andExpect(status().isNotFound());

        var person = registerClient();
        var needle = person.email().substring(0, person.email().indexOf('@')).toUpperCase();
        send(HttpMethod.GET, "/api/admin/users?q=" + needle, adminToken, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.email=='" + person.email() + "')]").exists());
    }

    // --- business rules over HTTP -----------------------------------------------

    @Test
    void schedulingWithSomeoneWhoIsNotAnInstructorIsRejected() throws Exception {
        var client = registerClient();
        var activityId = createActivity("Rules " + UUID.randomUUID(), 6);

        send(HttpMethod.POST, "/api/admin/sessions", adminToken,
                        scheduleBody(activityId, saLaQId(), client.id(), start, null))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("instructor")));
    }

    @Test
    void anActivityBiggerThanTheRoomIsRejected() throws Exception {
        send(HttpMethod.POST, "/api/admin/activities", adminToken,
                        "{\"name\":\"Too big\",\"defaultCapacity\":9,\"durationMinutes\":60}")
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void invalidBodiesAreRejectedWith400() throws Exception {
        send(HttpMethod.POST, "/api/admin/activities", adminToken, "{\"name\":\"\",\"defaultCapacity\":0,\"durationMinutes\":0}")
                .andExpect(status().isBadRequest());
        send(HttpMethod.POST, "/api/admin/sessions", adminToken, "{}").andExpect(status().isBadRequest());
    }

    @Test
    void cancellingAnUnknownSessionIs404() throws Exception {
        send(HttpMethod.POST, "/api/admin/sessions/" + UUID.randomUUID() + "/cancel", adminToken, null)
                .andExpect(status().isNotFound());
    }

    @Test
    void anAdminCannotChangeTheirOwnRole() throws Exception {
        var me =
                send(HttpMethod.GET, "/api/me", adminToken, null).andReturn().getResponse().getContentAsString();

        send(HttpMethod.PUT, "/api/admin/users/" + find(ID, me) + "/role", adminToken, "{\"role\":\"CLIENT\"}")
                .andExpect(status().isUnprocessableEntity());
    }
}
