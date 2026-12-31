package cat.salaq.booking;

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
                                .content("{\"email\":\"%s\",\"displayName\":\"T\",\"password\":\"%s\",\"acceptsPrivacyPolicy\":true}".formatted(email, PASSWORD)))
                        .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return new Person(find(ID, body), login(email, PASSWORD));
    }

    /** Schedules a session through the admin API and returns its id. */
    private String scheduleSession(Instant startsAt, int capacity) throws Exception {
        var activity =
                call(HttpMethod.POST, "/api/admin/activities", adminToken,
                                "{\"name\":\"B %s\",\"defaultCapacity\":%d,\"durationMinutes\":60}".formatted(UUID.randomUUID(), capacity))
                        .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        var session =
                call(HttpMethod.POST, "/api/admin/sessions", adminToken,
                                "{\"activityId\":\"%s\",\"roomId\":\"%s\",\"instructorId\":\"%s\",\"startsAt\":\"%s\"}"
                                        .formatted(find(ID, activity), roomId, adminId, startsAt))
                        .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return find(ID, session);
    }

    private static Instant inDays(int days) {
        return Instant.now().truncatedTo(ChronoUnit.HOURS).plus(Duration.ofDays(days));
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
