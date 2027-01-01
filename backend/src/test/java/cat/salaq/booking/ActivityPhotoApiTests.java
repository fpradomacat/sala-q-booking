package cat.salaq.booking;

import cat.salaq.booking.IntegrationTest;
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
@IntegrationTest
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

    private String newActivity(Person owner) throws Exception {
        var body = call(HttpMethod.POST, "/api/instructor/activities", owner.token(),
                        "{\"name\":\"Pic %s\",\"description\":\"d\",\"defaultCapacity\":6,\"durationMinutes\":60}".formatted(UUID.randomUUID()))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return find(ID, body);
    }

    private static byte[] jpeg() throws IOException {
        var out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(1200, 1200, BufferedImage.TYPE_INT_RGB), "jpg", out);
        return out.toByteArray();
    }

    private ResultActions put(String activity, String token, byte[] bytes) throws Exception {
        var request = multipart(HttpMethod.PUT, "/api/activities/" + activity + "/photo")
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
    void theRoutesNeedTheRightRole_butReadingAPictureIsPublic() throws Exception {
        var coach = newPerson("INSTRUCTOR");
        var client = newPerson("CLIENT");
        var activity = newActivity(coach);

        call(HttpMethod.GET, "/api/instructor/activities", null, null).andExpect(status().isUnauthorized());
        call(HttpMethod.GET, "/api/instructor/activities", client.token(), null).andExpect(status().isForbidden());
        call(HttpMethod.GET, "/api/instructor/activities", adminToken, null).andExpect(status().isForbidden());
        call(HttpMethod.POST, "/api/instructor/activities", adminToken,
                "{\"name\":\"X\",\"defaultCapacity\":4,\"durationMinutes\":60}").andExpect(status().isForbidden());
        put(activity, null, jpeg()).andExpect(status().isUnauthorized());
        put(activity, client.token(), jpeg()).andExpect(status().isForbidden());
        put(activity, adminToken, jpeg()).andExpect(status().isForbidden());
        call(HttpMethod.GET, "/api/activities/" + activity + "/photo", null, null).andExpect(status().isNotFound());
    }

    @Test
    void thereIsNoCatalogueManagedByAdministrators() throws Exception {
        call(HttpMethod.POST, "/api/admin/activities", adminToken,
                "{\"name\":\"X\",\"defaultCapacity\":4,\"durationMinutes\":60}").andExpect(status().is4xxClientError());
        call(HttpMethod.DELETE, "/api/admin/activities/" + UUID.randomUUID(), adminToken, null).andExpect(status().is4xxClientError());
    }

    @Test
    void anInstructorManagesOnlyTheirOwnActivities() throws Exception {
        var coach = newPerson("INSTRUCTOR");
        var other = newPerson("INSTRUCTOR");
        var mine = newActivity(coach);
        newActivity(other);

        call(HttpMethod.GET, "/api/instructor/activities", coach.token(), null)
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(mine))
                .andExpect(jsonPath("$[0].ownerId").value(coach.id()));
        call(HttpMethod.PUT, "/api/instructor/activities/" + mine, other.token(),
                "{\"name\":\"Stolen\",\"defaultCapacity\":4,\"durationMinutes\":60}").andExpect(status().isForbidden());
        call(HttpMethod.PUT, "/api/instructor/activities/" + mine, coach.token(),
                "{\"name\":\"Renamed\",\"description\":\"x\",\"defaultCapacity\":5,\"durationMinutes\":45}").andExpect(status().isNoContent());
        call(HttpMethod.GET, "/api/instructor/activities", coach.token(), null)
                .andExpect(jsonPath("$[0].name").value("Renamed"))
                .andExpect(jsonPath("$[0].durationMinutes").value(45));
        call(HttpMethod.POST, "/api/instructor/activities", coach.token(),
                "{\"name\":\"Too big\",\"defaultCapacity\":99,\"durationMinutes\":60}").andExpect(status().isUnprocessableEntity());
        call(HttpMethod.POST, "/api/instructor/activities", coach.token(),
                "{\"name\":\"\",\"defaultCapacity\":0,\"durationMinutes\":0}").andExpect(status().isBadRequest());
        call(HttpMethod.DELETE, "/api/instructor/activities/" + mine, other.token(), null).andExpect(status().isForbidden());
        call(HttpMethod.DELETE, "/api/instructor/activities/" + mine, coach.token(), null).andExpect(status().isNoContent());
        call(HttpMethod.DELETE, "/api/instructor/activities/" + mine, coach.token(), null).andExpect(status().isNotFound());
    }

    @Test
    void anActivityWithSessionsCannotBeDeleted() throws Exception {
        var coach = newPerson("INSTRUCTOR");
        var activity = newActivity(coach);
        sessionOf(activity, coach.id());

        call(HttpMethod.DELETE, "/api/instructor/activities/" + activity, coach.token(), null)
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void theOwnersPictureIsPublicAndOnlyTheyChangeIt() throws Exception {
        var coach = newPerson("INSTRUCTOR");
        var other = newPerson("INSTRUCTOR");
        var activity = newActivity(coach);

        put(activity, other.token(), jpeg()).andExpect(status().isForbidden());
        put(activity, coach.token(), jpeg()).andExpect(status().isNoContent());

        var image = call(HttpMethod.GET, "/api/activities/" + activity + "/photo", null, null)
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/jpeg"))
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("immutable")))
                .andReturn().getResponse().getContentAsByteArray();
        var decoded = ImageIO.read(new java.io.ByteArrayInputStream(image));
        assertThat(decoded.getWidth() * 2).isEqualTo(decoded.getHeight() * 3);
        call(HttpMethod.GET, "/api/instructor/activities", coach.token(), null).andExpect(jsonPath("$[0].photoVersion").isNumber());

        call(HttpMethod.DELETE, "/api/activities/" + activity + "/photo", other.token(), null).andExpect(status().isForbidden());
        call(HttpMethod.DELETE, "/api/activities/" + activity + "/photo", coach.token(), null).andExpect(status().isNoContent());
        call(HttpMethod.GET, "/api/activities/" + activity + "/photo", null, null).andExpect(status().isNotFound());
    }

    @Test
    void theSessionAnnouncesThePictureVersionItWillShow() throws Exception {
        var coach = newPerson("INSTRUCTOR");
        var activity = newActivity(coach);
        var session = sessionOf(activity, coach.id());

        call(HttpMethod.GET, "/api/sessions/" + session, null, null).andExpect(jsonPath("$.activityPhotoVersion").doesNotExist());

        put(activity, coach.token(), jpeg()).andExpect(status().isNoContent());

        call(HttpMethod.GET, "/api/sessions/" + session, null, null).andExpect(jsonPath("$.activityPhotoVersion").isNumber());
    }

    @Test
    void whatIsNotAPictureIsRefused() throws Exception {
        var coach = newPerson("INSTRUCTOR");
        var activity = newActivity(coach);

        put(activity, coach.token(), "<svg/>".getBytes()).andExpect(status().isUnprocessableEntity());
        put(UUID.randomUUID().toString(), coach.token(), jpeg()).andExpect(status().isNotFound());
    }
}
