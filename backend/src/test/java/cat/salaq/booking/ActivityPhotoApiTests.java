package cat.salaq.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Duration;
import java.util.UUID;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/** Activity pictures over HTTP: who may set them, what is public, and how sessions resolve them. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@TestPropertySource(
        properties = {
            "salaq.bootstrap.admin-email=admin-actphotos@example.com",
            "salaq.bootstrap.admin-password=an-admin-password-for-tests"
        })
class ActivityPhotoApiTests {

    private static final String PASSWORD = "a-long-enough-password";
    private static final Pattern ID = Pattern.compile("\"id\":\"([^\"]+)\"");
    private static final Pattern TOKEN = Pattern.compile("\"accessToken\":\"([^\"]+)\"");

    @Autowired MockMvc mockMvc;

    private String adminToken;

    private record Person(String id, String token) {}

    @BeforeEach
    void signIn() throws Exception {
        adminToken = login("admin-actphotos@example.com", "an-admin-password-for-tests");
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
        return new Person(find(ID, body), login(email, PASSWORD));
    }

    private String newActivity() throws Exception {
        var body = call(HttpMethod.POST, "/api/admin/activities", adminToken,
                        "{\"name\":\"Pic %s\",\"description\":\"d\",\"defaultCapacity\":6,\"durationMinutes\":60}".formatted(UUID.randomUUID()))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return find(ID, body);
    }

    private static byte[] jpeg() throws IOException {
        var out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(1200, 1200, BufferedImage.TYPE_INT_RGB), "jpg", out);
        return out.toByteArray();
    }

    private ResultActions put(String activity, String query, String token, byte[] bytes) throws Exception {
        var request = multipart(HttpMethod.PUT, "/api/activities/" + activity + "/photo" + query)
                .file(new MockMultipartFile("file", "a.jpg", "image/jpeg", bytes));
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        return mockMvc.perform(request);
    }

    private String sessionOf(String activity, String instructor) throws Exception {
        var room = find(ID, call(HttpMethod.GET, "/api/admin/rooms", adminToken, null).andReturn().getResponse().getContentAsString());
        var start = TestSlots.inDays(150);
        var body = call(HttpMethod.POST, "/api/admin/sessions", adminToken,
                        "{\"activityId\":\"%s\",\"roomId\":\"%s\",\"instructorId\":\"%s\",\"startsAt\":\"%s\"}"
                                .formatted(activity, room, instructor, start))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return find(ID, body);
    }

    // --- tests --------------------------------------------------------------------

    @Test
    void changingNeedsTheRightRole_butReadingIsPublic() throws Exception {
        var activity = newActivity();
        var client = newPerson("CLIENT");
        var coach = newPerson("INSTRUCTOR");

        put(activity, "", null, jpeg()).andExpect(status().isUnauthorized());
        put(activity, "", client.token(), jpeg()).andExpect(status().isForbidden());
        put(activity, "?scope=DEFAULT", coach.token(), jpeg()).andExpect(status().isForbidden());
        call(HttpMethod.GET, "/api/me/activity-photos", null, null).andExpect(status().isUnauthorized());
        call(HttpMethod.GET, "/api/activities/" + activity + "/photo", null, null).andExpect(status().isNotFound());
    }

    @Test
    void anInstructorsPictureIsPublicAndTheDefaultCoversTheOthers() throws Exception {
        var activity = newActivity();
        var coach = newPerson("INSTRUCTOR");
        var other = newPerson("INSTRUCTOR");

        put(activity, "", coach.token(), jpeg()).andExpect(status().isNoContent());
        put(activity, "?scope=DEFAULT", adminToken, jpeg()).andExpect(status().isNoContent());

        var image = call(HttpMethod.GET, "/api/activities/" + activity + "/photo?instructor=" + coach.id(), null, null)
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/jpeg"))
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("immutable")))
                .andReturn().getResponse().getContentAsByteArray();
        var decoded = ImageIO.read(new java.io.ByteArrayInputStream(image));
        assertThat(decoded.getWidth() * 2).isEqualTo(decoded.getHeight() * 3);
        call(HttpMethod.GET, "/api/activities/" + activity + "/photo?instructor=" + other.id(), null, null)
                .andExpect(status().isOk()); // the default
        call(HttpMethod.GET, "/api/me/activity-photos", coach.token(), null)
                .andExpect(jsonPath("$[?(@.scope=='ME')].activityId").value(activity))
                .andExpect(jsonPath("$[?(@.scope=='DEFAULT' && @.activityId=='%s')]".formatted(activity)).isNotEmpty());
    }

    @Test
    void theSessionAnnouncesThePictureVersionItWillShow() throws Exception {
        var activity = newActivity();
        var coach = newPerson("INSTRUCTOR");
        var session = sessionOf(activity, coach.id());

        call(HttpMethod.GET, "/api/sessions/" + session, null, null).andExpect(jsonPath("$.activityPhotoVersion").doesNotExist());

        put(activity, "", coach.token(), jpeg()).andExpect(status().isNoContent());

        call(HttpMethod.GET, "/api/sessions/" + session, null, null).andExpect(jsonPath("$.activityPhotoVersion").isNumber());
    }

    @Test
    void removingMyPictureLeavesTheDefault() throws Exception {
        var activity = newActivity();
        var coach = newPerson("INSTRUCTOR");
        put(activity, "?scope=DEFAULT", adminToken, jpeg()).andExpect(status().isNoContent());
        put(activity, "", coach.token(), jpeg()).andExpect(status().isNoContent());

        call(HttpMethod.DELETE, "/api/activities/" + activity + "/photo", coach.token(), null).andExpect(status().isNoContent());

        call(HttpMethod.GET, "/api/me/activity-photos", coach.token(), null)
                .andExpect(jsonPath("$[?(@.scope=='ME')]").isEmpty());
        call(HttpMethod.GET, "/api/activities/" + activity + "/photo?instructor=" + coach.id(), null, null)
                .andExpect(status().isOk());
    }

    @Test
    void whatIsNotAPictureIsRefused() throws Exception {
        var activity = newActivity();
        var coach = newPerson("INSTRUCTOR");

        put(activity, "", coach.token(), "<svg/>".getBytes()).andExpect(status().isUnprocessableEntity());
        put(UUID.randomUUID().toString(), "", coach.token(), jpeg()).andExpect(status().isNotFound());
    }
}
