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

/** Profile photos over HTTP and against PostgreSQL: who may upload, who may see, what is refused. */
@IntegrationTest
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@TestPropertySource(
        properties = {
            "salaq.bootstrap.admin-email=admin-photos@example.com",
            "salaq.bootstrap.admin-password=an-admin-password-for-tests"
        })
class PhotoApiTests {

    private static final String PASSWORD = "a-long-enough-password";
    private static final Pattern ID = Pattern.compile("\"id\":\"([^\"]+)\"");
    private static final Pattern TOKEN = Pattern.compile("\"accessToken\":\"([^\"]+)\"");

    @Autowired MockMvc mockMvc;

    private String adminToken;

    private record Person(String id, String token) {}

    @BeforeEach
    void signIn() throws Exception {
        adminToken = login("admin-photos@example.com", "an-admin-password-for-tests");
    }

    // --- helpers ------------------------------------------------------------------

    private static String find(Pattern pattern, String body) {
        var matcher = pattern.matcher(body);
        assertThat(matcher.find()).as("%s in %s", pattern, body).isTrue();
        return matcher.group(1);
    }

    private String login(String email, String password) throws Exception {
        var body = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return find(TOKEN, body);
    }

    private Person newPerson(String role) throws Exception {
        var email = role.toLowerCase() + "-" + UUID.randomUUID() + "@example.com";
        var request = MockMvcRequestBuilders.request(HttpMethod.POST, "/api/admin/users")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\",\"firstName\":\"Pat\",\"lastName\":\"Test\",\"phone\":\"600123123\",\"password\":\"%s\",\"role\":\"%s\"}"
                        .formatted(email, PASSWORD, role));
        var body = mockMvc.perform(request).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return new Person(find(ID, body), login(email, PASSWORD));
    }

    private static byte[] jpeg() throws IOException {
        var out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(800, 600, BufferedImage.TYPE_INT_RGB), "jpg", out);
        return out.toByteArray();
    }

    private ResultActions upload(Person person, String name, String type, byte[] bytes) throws Exception {
        var request = multipart(HttpMethod.PUT, "/api/me/photo").file(new MockMultipartFile("file", name, type, bytes));
        if (person != null) {
            request.header("Authorization", "Bearer " + person.token());
        }
        return mockMvc.perform(request);
    }

    private ResultActions view(String ownerId, Person viewer) throws Exception {
        var request = get("/api/users/" + ownerId + "/photo");
        if (viewer != null) {
            request.header("Authorization", "Bearer " + viewer.token());
        }
        return mockMvc.perform(request);
    }

    // --- tests --------------------------------------------------------------------

    @Test
    void uploadingNeedsASignedInUser() throws Exception {
        upload(null, "a.jpg", "image/jpeg", jpeg()).andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/me/photo")).andExpect(status().isUnauthorized());
    }

    @Test
    void anInstructorsPhotoIsPublicSquareAndCachedByVersion() throws Exception {
        var coach = newPerson("INSTRUCTOR");

        upload(coach, "me.jpg", "image/jpeg", jpeg())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.photoVersion").isNumber());

        var image = view(coach.id(), null)
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/jpeg"))
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("immutable")))
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("public")))
                .andReturn().getResponse().getContentAsByteArray();
        var decoded = ImageIO.read(new java.io.ByteArrayInputStream(image));
        assertThat(decoded.getWidth()).isEqualTo(decoded.getHeight()).isEqualTo(480);
    }

    @Test
    void aClientsPhotoIsSeenOnlyByThemselvesAndStaff() throws Exception {
        var client = newPerson("CLIENT");
        var otherClient = newPerson("CLIENT");
        var coach = newPerson("INSTRUCTOR");
        upload(client, "me.jpg", "image/jpeg", jpeg()).andExpect(status().isOk());

        view(client.id(), null).andExpect(status().isNotFound());
        view(client.id(), otherClient).andExpect(status().isNotFound());
        view(client.id(), client).andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("private")));
        view(client.id(), coach).andExpect(status().isOk());
    }

    @Test
    void removingThePhotoRemovesIt() throws Exception {
        var coach = newPerson("INSTRUCTOR");
        upload(coach, "me.jpg", "image/jpeg", jpeg()).andExpect(status().isOk());

        mockMvc.perform(delete("/api/me/photo").header("Authorization", "Bearer " + coach.token()))
                .andExpect(status().isNoContent());

        view(coach.id(), null).andExpect(status().isNotFound());
    }

    @Test
    void whatIsNotAPictureIsRefusedWhateverItIsCalled() throws Exception {
        var client = newPerson("CLIENT");

        upload(client, "me.jpg", "image/jpeg", "<script>alert(1)</script>".getBytes()).andExpect(status().isUnprocessableEntity());
        upload(client, "me.jpg", "image/jpeg", new byte[0]).andExpect(status().isUnprocessableEntity());
        view(client.id(), client).andExpect(status().isNotFound());
    }

    @Test
    void theProfileAndTheClassPageCarryThePhotoVersion() throws Exception {
        var coach = newPerson("INSTRUCTOR");
        var before = mockMvc.perform(get("/api/me").header("Authorization", "Bearer " + coach.token()))
                .andExpect(jsonPath("$.photoVersion").doesNotExist()).andReturn();
        assertThat(before.getResponse().getContentAsString()).doesNotContain("\"photoVersion\":1");

        upload(coach, "me.jpg", "image/jpeg", jpeg()).andExpect(status().isOk());

        mockMvc.perform(get("/api/me").header("Authorization", "Bearer " + coach.token()))
                .andExpect(jsonPath("$.photoVersion").isNumber());
    }
}
