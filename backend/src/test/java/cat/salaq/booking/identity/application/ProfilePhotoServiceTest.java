package cat.salaq.booking.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cat.salaq.booking.identity.domain.Role;
import cat.salaq.booking.media.UploadLimiter;
import cat.salaq.booking.identity.domain.UserId;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ProfilePhotoServiceTest {

    private final IdentityFakes.Users users = new IdentityFakes.Users();
    private final IdentityFakes.Photos photos = new IdentityFakes.Photos();
    private final Clock clock = Clock.fixed(Instant.parse("2027-01-10T10:00:00Z"), ZoneOffset.UTC);
    private final ProfilePhotoService service =
            new ProfilePhotoService(photos, users, new UploadLimiter(clock), clock);

    private UserId client;
    private UserId coach;
    private byte[] jpeg;

    @BeforeEach
    void setUp() throws IOException {
        client = IdentityFakes.addUser(users, "client@example.com", Role.CLIENT);
        coach = IdentityFakes.addUser(users, "coach@example.com", Role.INSTRUCTOR);
        var out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(60, 60, BufferedImage.TYPE_INT_RGB), "jpg", out);
        jpeg = out.toByteArray();
    }

    private static Optional<ProfilePhotoService.Viewer> as(UserId id, Role role) {
        return Optional.of(new ProfilePhotoService.Viewer(id.value(), role));
    }

    @Test
    void anInstructorsPhotoIsPublic() {
        service.replace(coach, jpeg);

        assertThat(service.view(coach, Optional.empty())).isPresent();
        assertThat(service.isPublic(coach)).isTrue();
    }

    @Test
    void aClientsPhotoIsSeenByThemselvesAndStaffOnly() {
        service.replace(client, jpeg);
        var otherClient = new UserId(UUID.randomUUID());

        assertThat(service.view(client, Optional.empty())).isEmpty();
        assertThat(service.view(client, as(otherClient, Role.CLIENT))).isEmpty();
        assertThat(service.view(client, as(client, Role.CLIENT))).isPresent();
        assertThat(service.view(client, as(coach, Role.INSTRUCTOR))).isPresent();
        assertThat(service.view(client, as(otherClient, Role.ADMIN))).isPresent();
        assertThat(service.isPublic(client)).isFalse();
    }

    @Test
    void replacingChangesTheVersionAndRemovingDeletesIt() {
        service.replace(coach, jpeg);
        var first = photos.find(coach).orElseThrow().version();

        service.remove(coach);

        assertThat(service.view(coach, Optional.empty())).isEmpty();
        assertThat(first).isPositive();
    }

    @Test
    void anUnknownPersonHasNoPhoto() {
        assertThat(service.view(new UserId(UUID.randomUUID()), Optional.empty())).isEmpty();
    }

    @Test
    void uploadsAreLimitedPerPerson() {
        for (int i = 0; i < UploadLimiter.MAX_UPLOADS; i++) {
            service.replace(coach, jpeg);
        }

        assertThatThrownBy(() -> service.replace(coach, jpeg)).isInstanceOf(cat.salaq.booking.media.TooManyUploadsException.class);
        service.replace(client, jpeg); // somebody else is not affected
    }
}
