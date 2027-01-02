package cat.salaq.booking;

import cat.salaq.booking.IntegrationTest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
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
 * The booking journey over HTTP, from an admin scheduling a session to clients booking,
 * waiting, cancelling and being promoted. Crosses identity, scheduling and booking.
 */
@IntegrationTest
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@TestPropertySource(
        properties = {
            "salaq.bootstrap.admin-email=admin-booking@example.com",
            "salaq.bootstrap.admin-password=an-admin-password-for-tests"
        })
class BookingApiTests {

    private static final String PASSWORD = "a-long-enough-password";
    private static final Pattern ID = Pattern.compile("\"id\":\"([^\"]+)\"");
    private static final Pattern TOKEN = Pattern.compile("\"accessToken\":\"([^\"]+)\"");

    @Autowired MockMvc mockMvc;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;

    private String adminToken;
    private String adminId;
    private String roomId;

    private record Person(String id, String token) {}

    @BeforeEach
    void signInAsAdmin() throws Exception {
        adminToken = login("admin-booking@example.com", "an-admin-password-for-tests");
        adminId = find(ID, call(HttpMethod.GET, "/api/me", adminToken, null).andReturn().getResponse().getContentAsString());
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

    private Person newClient() throws Exception {
        var email = "client-" + UUID.randomUUID() + "@example.com";
        var body =
                mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                                .content("{\"email\":\"%s\",\"firstName\":\"T\",\"lastName\":\"Test\",\"phone\":\"600123123\",\"password\":\"%s\",\"acceptsPrivacyPolicy\":true}".formatted(email, PASSWORD)))
                        .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        // Self-registered clients must confirm their e-mail before booking; do it as the link would.
        jdbc.update("update app_user set email_verified = true where email = ?", email);
        return new Person(find(ID, body), login(email, PASSWORD));
    }

    /** Schedules a session through the admin API and returns its id. */
    private String scheduleSession(Instant startsAt, int capacity) throws Exception {
        var activity = TestActivities.insert(jdbc, UUID.randomUUID(), "B " + UUID.randomUUID(), capacity);
        var session =
                call(HttpMethod.POST, "/api/admin/sessions", adminToken,
                                "{\"activityId\":\"%s\",\"roomId\":\"%s\",\"instructorId\":\"%s\",\"startsAt\":\"%s\"}"
                                        .formatted(activity, roomId, adminId, startsAt))
                        .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return find(ID, session);
    }

    private static Instant inDays(int days) {
        return TestSlots.inDays(days);
    }

    private String book(String sessionId, Person person, String expectedStatus) throws Exception {
        var body =
                call(HttpMethod.POST, "/api/sessions/" + sessionId + "/bookings", person.token(), null)
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.status").value(expectedStatus))
                        .andReturn().getResponse().getContentAsString();
        return find(ID, body);
    }

    private void expectMyBookingStatus(Person person, String bookingId, String expected) throws Exception {
        call(HttpMethod.GET, "/api/me/bookings", person.token(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id=='" + bookingId + "')].status").value(hasItem(expected)));
    }

    // --- tests ---------------------------------------------------------------------

    private static String sha256(String text) throws Exception {
        return java.util.HexFormat.of()
                .formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(text.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }

    @Test
    void aSelfRegisteredClientCannotBookUntilTheyFollowTheEmailLink() throws Exception {
        var sessionId = scheduleSession(inDays(5), 8);
        var email = "fresh-" + UUID.randomUUID() + "@example.com";
        var registered =
                mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                                .content("{\"email\":\"%s\",\"firstName\":\"Fresh\",\"lastName\":\"Test\",\"phone\":\"600123123\",\"password\":\"%s\",\"acceptsPrivacyPolicy\":true}".formatted(email, PASSWORD)))
                        .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        var token = login(email, PASSWORD);

        call(HttpMethod.POST, "/api/sessions/" + sessionId + "/bookings", token, null)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("EMAIL_NOT_VERIFIED"));
        call(HttpMethod.GET, "/api/me", token, null).andExpect(jsonPath("$.emailVerified").value(false));

        // The e-mail carries a secret link; store the hash of a token we know, as the service would.
        jdbc.update(
                "insert into email_verification_token (token_hash, user_id, created_at, expires_at) values (?, ?::uuid, now(), now() + interval '1 day')",
                sha256("known-link-token"), find(ID, registered));
        call(HttpMethod.POST, "/api/auth/verify-email", null, "{\"token\":\"known-link-token\"}").andExpect(status().isNoContent());
        call(HttpMethod.POST, "/api/auth/verify-email", null, "{\"token\":\"known-link-token\"}").andExpect(status().isBadRequest());

        call(HttpMethod.POST, "/api/sessions/" + sessionId + "/bookings", token, null).andExpect(status().isCreated());
    }

    @Test
    void anAccountCreatedByAnAdminCanBookStraightAway() throws Exception {
        var sessionId = scheduleSession(inDays(5), 8);
        var email = "made-" + UUID.randomUUID() + "@example.com";
        call(HttpMethod.POST, "/api/admin/users", adminToken,
                        "{\"email\":\"%s\",\"firstName\":\"Made\",\"lastName\":\"Test\",\"phone\":\"600123123\",\"password\":\"%s\",\"role\":\"CLIENT\"}".formatted(email, PASSWORD))
                .andExpect(status().isCreated());
        var token = login(email, PASSWORD);

        call(HttpMethod.GET, "/api/me", token, null).andExpect(jsonPath("$.emailVerified").value(true));
        call(HttpMethod.POST, "/api/sessions/" + sessionId + "/bookings", token, null).andExpect(status().isCreated());
    }

    @Test
    void bookingNeedsASignedInUser() throws Exception {
        var sessionId = scheduleSession(inDays(5), 8);

        call(HttpMethod.POST, "/api/sessions/" + sessionId + "/bookings", null, null).andExpect(status().isUnauthorized());
        call(HttpMethod.DELETE, "/api/bookings/" + UUID.randomUUID(), null, null).andExpect(status().isUnauthorized());
        call(HttpMethod.GET, "/api/me/bookings", null, null).andExpect(status().isUnauthorized());
    }

    @Test
    void availabilityIsPublicAndShowsOnlyCounts() throws Exception {
        var start = inDays(6);
        var sessionId = scheduleSession(start, 1);
        book(sessionId, newClient(), "CONFIRMED");
        book(sessionId, newClient(), "WAITLISTED");

        var body =
                call(HttpMethod.GET, "/api/sessions/availability?from=" + start.minusSeconds(60) + "&to=" + start.plusSeconds(60), null, null)
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$[?(@.sessionId=='" + sessionId + "')].confirmed").value(hasItem(1)))
                        .andExpect(jsonPath("$[?(@.sessionId=='" + sessionId + "')].waiting").value(hasItem(1)))
                        .andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContain("clientId");
    }

    @Test
    void thePeopleSearchForInstructorsIsNotOpenToClientsOrVisitors() throws Exception {
        var ana = newClient();

        call(HttpMethod.GET, "/api/instructor/people?q=test", ana.token(), null).andExpect(status().isForbidden());
        call(HttpMethod.GET, "/api/instructor/people?q=test", null, null).andExpect(status().isUnauthorized());
    }

    @Test
    void aClientCannotPutPeopleInASessionThroughTheSharedEndpoint() throws Exception {
        var sessionId = scheduleSession(inDays(5), 8);
        var ana = newClient();
        var ben = newClient();

        call(HttpMethod.POST, "/api/sessions/" + sessionId + "/roster", ana.token(), "{\"clientId\":\"%s\"}".formatted(ben.id()))
                .andExpect(status().isForbidden());
    }

    @Test
    void anAdministratorPutsSomeoneInThroughTheSharedEndpoint() throws Exception {
        var sessionId = scheduleSession(inDays(5), 8);
        var ana = newClient();

        call(HttpMethod.POST, "/api/sessions/" + sessionId + "/roster", adminToken, "{\"clientId\":\"%s\"}".formatted(ana.id()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
    }

    @Test
    void theAgendaIsForStaffOnlyAndComesInPages() throws Exception {
        scheduleSession(inDays(5), 8);
        var ana = newClient();

        call(HttpMethod.GET, "/api/sessions/upcoming", null, null).andExpect(status().isUnauthorized());
        call(HttpMethod.GET, "/api/sessions/upcoming", ana.token(), null).andExpect(status().isForbidden());
        call(HttpMethod.GET, "/api/sessions/upcoming?page=0&size=1", adminToken, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.size").value(1))
                .andExpect(jsonPath("$.pages").isNumber());
        call(HttpMethod.GET, "/api/sessions/upcoming?size=1000", adminToken, null).andExpect(status().is4xxClientError());
        call(HttpMethod.GET, "/api/sessions/upcoming?q=zzz-no-such-activity", adminToken, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0));
    }

    @Test
    void availabilityNeedsAValidRange() throws Exception {
        var now = Instant.now();
        call(HttpMethod.GET, "/api/sessions/availability?from=" + now + "&to=" + now, null, null).andExpect(status().isBadRequest());
        call(HttpMethod.GET, "/api/sessions/availability", null, null).andExpect(status().isBadRequest());
    }

    @Test
    void aNewlyScheduledSessionIsBookableRightAway() throws Exception {
        var sessionId = scheduleSession(inDays(5), 8);
        var ana = newClient();

        var bookingId = book(sessionId, ana, "CONFIRMED");

        expectMyBookingStatus(ana, bookingId, "CONFIRMED");
    }

    @Test
    void aFullSessionPutsTheNextClientOnTheWaitingListAndCancellingPromotesThem() throws Exception {
        var sessionId = scheduleSession(inDays(5), 1);
        var ana = newClient();
        var ben = newClient();
        var carla = newClient();
        var anas = book(sessionId, ana, "CONFIRMED");
        var bens = book(sessionId, ben, "WAITLISTED");
        var carlas = book(sessionId, carla, "WAITLISTED");

        call(HttpMethod.DELETE, "/api/bookings/" + anas, ana.token(), null).andExpect(status().isNoContent());

        expectMyBookingStatus(ana, anas, "CANCELLED");
        expectMyBookingStatus(ben, bens, "CONFIRMED"); // first in line
        expectMyBookingStatus(carla, carlas, "WAITLISTED");
    }

    @Test
    void bookingTwiceIsAConflict() throws Exception {
        var sessionId = scheduleSession(inDays(5), 8);
        var ana = newClient();
        book(sessionId, ana, "CONFIRMED");

        call(HttpMethod.POST, "/api/sessions/" + sessionId + "/bookings", ana.token(), null)
                .andExpect(status().isConflict());
    }

    @Test
    void anUnknownSessionIs404() throws Exception {
        call(HttpMethod.POST, "/api/sessions/" + UUID.randomUUID() + "/bookings", newClient().token(), null)
                .andExpect(status().isNotFound());
    }

    @Test
    void aClientCannotCancelSomeoneElsesBooking() throws Exception {
        var sessionId = scheduleSession(inDays(5), 8);
        var ana = newClient();
        var ben = newClient();
        var anas = book(sessionId, ana, "CONFIRMED");

        call(HttpMethod.DELETE, "/api/bookings/" + anas, ben.token(), null).andExpect(status().isNotFound());

        expectMyBookingStatus(ana, anas, "CONFIRMED");
    }

    @Test
    void closeToTheStartOnlyAnAdminCanCancelAConfirmedBooking() throws Exception {
        var sessionId = scheduleSession(Instant.now().plus(Duration.ofHours(5)), 8); // inside the 24 h deadline
        var ana = newClient();
        var anas = book(sessionId, ana, "CONFIRMED");

        call(HttpMethod.DELETE, "/api/bookings/" + anas, ana.token(), null)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("Too late")));
        expectMyBookingStatus(ana, anas, "CONFIRMED");

        call(HttpMethod.DELETE, "/api/bookings/" + anas, adminToken, null).andExpect(status().isNoContent());
        expectMyBookingStatus(ana, anas, "CANCELLED");
    }

    @Test
    void cancellingTheSessionCancelsEveryBookingByTheStudio() throws Exception {
        var sessionId = scheduleSession(inDays(5), 1);
        var ana = newClient();
        var ben = newClient();
        var anas = book(sessionId, ana, "CONFIRMED");
        var bens = book(sessionId, ben, "WAITLISTED");

        call(HttpMethod.POST, "/api/admin/sessions/" + sessionId + "/cancel", adminToken, null).andExpect(status().isNoContent());

        expectMyBookingStatus(ana, anas, "CANCELLED_BY_STUDIO");
        expectMyBookingStatus(ben, bens, "CANCELLED_BY_STUDIO");
        call(HttpMethod.POST, "/api/sessions/" + sessionId + "/bookings", newClient().token(), null)
                .andExpect(status().isUnprocessableEntity());
    }
}
