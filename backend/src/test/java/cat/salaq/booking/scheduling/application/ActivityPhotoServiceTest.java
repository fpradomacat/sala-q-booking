package cat.salaq.booking.scheduling.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cat.salaq.booking.media.InvalidImageException;
import cat.salaq.booking.scheduling.domain.Activity;
import cat.salaq.booking.scheduling.domain.ActivityId;
import java.awt.image.BufferedImage;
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

    private final Activity yoga = new Activity(ActivityId.newId(), "Yoga", "", 6, Duration.ofMinutes(60));
    private final Requester admin = new Requester(UUID.randomUUID(), true, false);
    private final Requester coach = new Requester(UUID.randomUUID(), false, true);
    private final Requester otherCoach = new Requester(UUID.randomUUID(), false, true);
    private final Requester client = new Requester(UUID.randomUUID(), false, false);
    private byte[] picture;

    @BeforeEach
    void setUp() throws IOException {
        activities.save(yoga);
        var out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(300, 300, BufferedImage.TYPE_INT_RGB), "jpg", out);
        picture = out.toByteArray();
    }

    @Test
    void anInstructorsOwnPictureIsShownOnTheirSessionsAndNotOnAnothersWhoHasNone() {
        service.replace(yoga.id(), ActivityPhotoService.Scope.ME, picture, coach);

        assertThat(service.view(yoga.id(), coach.userId())).isPresent();
        assertThat(service.view(yoga.id(), otherCoach.userId())).isEmpty();
    }

    @Test
    void theDefaultCoversInstructorsWithoutTheirOwn_andTheirOwnWins() {
        service.replace(yoga.id(), ActivityPhotoService.Scope.DEFAULT, picture, admin);
        var defaultVersion = photos.find(yoga.id(), ActivityPhotos.DEFAULT_OWNER).orElseThrow().version();
        assertThat(service.view(yoga.id(), otherCoach.userId())).isPresent();

        service.replace(yoga.id(), ActivityPhotoService.Scope.ME, picture, coach);

        var own = service.view(yoga.id(), coach.userId()).orElseThrow();
        assertThat(own).isNotSameAs(photos.find(yoga.id(), ActivityPhotos.DEFAULT_OWNER).orElseThrow());
        assertThat(defaultVersion).isPositive();
    }

    @Test
    void versionsResolveToTheInstructorsPictureElseTheDefaultElseNothing() {
        var mine = new ActivityPhotoService.Key(yoga.id(), coach.userId());
        var theirs = new ActivityPhotoService.Key(yoga.id(), otherCoach.userId());

        assertThat(service.versions(List.of(mine, theirs))).isEmpty();

        service.replace(yoga.id(), ActivityPhotoService.Scope.DEFAULT, picture, admin);
        var fallback = service.versions(List.of(mine, theirs));
        assertThat(fallback).containsOnlyKeys(mine, theirs);
        assertThat(fallback.get(mine)).isEqualTo(fallback.get(theirs));

        service.replace(yoga.id(), ActivityPhotoService.Scope.ME, picture, coach);
        assertThat(service.versions(List.of(mine))).containsKey(mine);
    }

    @Test
    void onlyAdminsSetTheDefault_andClientsSetNothing() {
        assertThatThrownBy(() -> service.replace(yoga.id(), ActivityPhotoService.Scope.DEFAULT, picture, coach))
                .isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.replace(yoga.id(), ActivityPhotoService.Scope.ME, picture, client))
                .isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.remove(yoga.id(), ActivityPhotoService.Scope.ME, client))
                .isInstanceOf(ForbiddenException.class);
        assertThat(photos.stored).isEmpty();
    }

    @Test
    void removingOnlyTouchesTheCallersOwnPicture() {
        service.replace(yoga.id(), ActivityPhotoService.Scope.ME, picture, coach);
        service.replace(yoga.id(), ActivityPhotoService.Scope.ME, picture, otherCoach);

        service.remove(yoga.id(), ActivityPhotoService.Scope.ME, coach);

        assertThat(service.view(yoga.id(), coach.userId())).isEmpty();
        assertThat(service.view(yoga.id(), otherCoach.userId())).isPresent();
    }

    @Test
    void anUnknownActivityAndANonPictureAreRefused() {
        assertThatThrownBy(() -> service.replace(ActivityId.newId(), ActivityPhotoService.Scope.ME, picture, coach))
                .isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.replace(yoga.id(), ActivityPhotoService.Scope.ME, "nope".getBytes(), coach))
                .isInstanceOf(InvalidImageException.class);
    }

    @Test
    void theStoredPictureIsAThreeByTwoBanner() throws IOException {
        service.replace(yoga.id(), ActivityPhotoService.Scope.ME, picture, coach);

        var stored = service.view(yoga.id(), coach.userId()).orElseThrow();
        var image = ImageIO.read(new java.io.ByteArrayInputStream(stored.bytes()));
        assertThat(image.getWidth() * 2).isEqualTo(image.getHeight() * 3);
    }
}
