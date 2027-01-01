package cat.salaq.booking.scheduling.infrastructure.web;

import cat.salaq.booking.scheduling.application.ActivityPhotoService;
import cat.salaq.booking.scheduling.application.NotFoundException;
import cat.salaq.booking.scheduling.application.Requester;
import cat.salaq.booking.scheduling.domain.ActivityId;
import java.io.IOException;
import java.time.Duration;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** The picture of an activity. Reading is open (it is public); changing is for the owner only. */
@RestController
class ActivityPhotoController {

    private final ActivityPhotoService photos;

    ActivityPhotoController(ActivityPhotoService photos) {
        this.photos = photos;
    }

    @GetMapping("/api/activities/{id}/photo")
    ResponseEntity<byte[]> photo(@PathVariable UUID id) {
        var stored = photos.view(new ActivityId(id)).orElseThrow(() -> new NotFoundException("No picture"));
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(stored.contentType()))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable())
                .body(stored.bytes());
    }

    @PutMapping("/api/activities/{id}/photo")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void replace(@PathVariable UUID id, @RequestPart("file") MultipartFile file, @AuthenticationPrincipal Jwt jwt) throws IOException {
        photos.replace(new ActivityId(id), file.getBytes(), requester(jwt));
    }

    @DeleteMapping("/api/activities/{id}/photo")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        photos.remove(new ActivityId(id), requester(jwt));
    }

    private static Requester requester(Jwt jwt) {
        return new Requester(UUID.fromString(jwt.getSubject()), false, "INSTRUCTOR".equals(jwt.getClaimAsString("role")));
    }
}
