package cat.salaq.booking.scheduling.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cat.salaq.booking.media.InvalidImageException;
import cat.salaq.booking.scheduling.domain.Activity;
import cat.salaq.booking.scheduling.domain.ActivityId;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ActivityPhotoServiceTest {

    private final InMemoryRepositories.Photos photos = new InMemoryRepositories.Photos();
    private final InMemoryRepositories.Activities activities = new InMemoryRepositories.Activities();
    private final ActivityPhotoService service = InMemoryRepositories.photoService(photos, activities);

    private final Requester coach = new Requester(UUID.randomUUID(), false, true);
    private final Requester other = new Requester(UUID.randomUUID(), false, true);
    private final Requester admin = new Requester(UUID.randomUUID(), true, false);
    private final Activity yoga = new Activity(ActivityId.newId(), coach.userId(), "Yoga", "", 6, Duration.ofMinutes(60));
    private byte[] picture;

    @BeforeEach
    void setUp() throws IOException {
        activities.save(yoga);
        var out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(300, 300, BufferedImage.TYPE_INT_RGB), "jpg", out);
        picture = out.toByteArray();
    }

    @Test
    void theOwnerSetsAThreeByTwoBannerEveryoneCanSee() throws IOException {
        service.replace(yoga.id(), picture, coach);

        var stored = service.view(yoga.id()).orElseThrow();
        var image = ImageIO.read(new ByteArrayInputStream(stored.bytes()));
        assertThat(image.getWidth() * 2).isEqualTo(image.getHeight() * 3);
        assertThat(service.versions(List.of(yoga.id()))).containsKey(yoga.id());
    }

    @Test
    void onlyTheOwnerChangesIt_notAnotherInstructorNorAnAdmin() {
        service.replace(yoga.id(), picture, coach);

        for (var intruder : List.of(other, admin)) {
            assertThatThrownBy(() -> service.replace(yoga.id(), picture, intruder)).isInstanceOf(ForbiddenException.class);
            assertThatThrownBy(() -> service.remove(yoga.id(), intruder)).isInstanceOf(ForbiddenException.class);
        }
        assertThat(service.view(yoga.id())).isPresent();
    }

    @Test
    void theOwnerRemovesIt_andAnActivityWithoutOneHasNoVersion() {
        service.replace(yoga.id(), picture, coach);

        service.remove(yoga.id(), coach);

        assertThat(service.view(yoga.id())).isEmpty();
        assertThat(service.versions(List.of(yoga.id()))).isEmpty();
    }

    @Test
    void anUnknownActivityAndANonPictureAreRefused() {
        assertThatThrownBy(() -> service.replace(ActivityId.newId(), picture, coach)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.replace(yoga.id(), "nope".getBytes(), coach)).isInstanceOf(InvalidImageException.class);
    }
}
