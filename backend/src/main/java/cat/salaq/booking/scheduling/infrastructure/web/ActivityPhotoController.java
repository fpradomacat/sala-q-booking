package cat.salaq.booking.scheduling.infrastructure.web;

import cat.salaq.booking.scheduling.application.ActivityPhotoService;
import cat.salaq.booking.scheduling.application.ActivityPhotos;
import cat.salaq.booking.scheduling.application.NotFoundException;
import cat.salaq.booking.scheduling.application.Requester;
import cat.salaq.booking.scheduling.domain.ActivityId;
import java.io.IOException;
import java.time.Duration;
import java.util.List;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Activity pictures. Reading is open (they are public); changing is for instructors (their own) and
 * administrators (their own or the default), decided in the service.
 */
@RestController
class ActivityPhotoController {

    /** {@code scope} is ME (the caller's own picture) or DEFAULT (administrators only). */
    record MyPhoto(UUID activityId, String scope, long version) {}

    private final ActivityPhotoService photos;

    ActivityPhotoController(ActivityPhotoService photos) {
        this.photos = photos;
    }

    @GetMapping("/api/activities/{id}/photo")
    ResponseEntity<byte[]> photo(@PathVariable UUID id, @RequestParam(required = false) UUID instructor) {
        var stored = photos.view(new ActivityId(id), instructor).orElseThrow(() -> new NotFoundException("No picture"));
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(stored.contentType()))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable())
                .body(stored.bytes());
    }

    @PutMapping("/api/activities/{id}/photo")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void replace(
            @PathVariable UUID id,
            @RequestParam(defaultValue = "ME") ActivityPhotoService.Scope scope,
            @RequestPart("file") MultipartFile file,
            @AuthenticationPrincipal Jwt jwt)
            throws IOException {
        photos.replace(new ActivityId(id), scope, file.getBytes(), requester(jwt));
    }

    @DeleteMapping("/api/activities/{id}/photo")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(
            @PathVariable UUID id,
            @RequestParam(defaultValue = "ME") ActivityPhotoService.Scope scope,
            @AuthenticationPrincipal Jwt jwt) {
        photos.remove(new ActivityId(id), scope, requester(jwt));
    }

    /** The caller's own pictures and the defaults, so the management screen can show what is set. */
    @GetMapping("/api/me/activity-photos")
    List<MyPhoto> mine(@AuthenticationPrincipal Jwt jwt) {
        return photos.mineAndDefaults(requester(jwt)).stream()
                .map(e -> new MyPhoto(e.activityId().value(), ActivityPhotos.DEFAULT_OWNER.equals(e.ownerId()) ? "DEFAULT" : "ME", e.version()))
                .toList();
    }

    private static Requester requester(Jwt jwt) {
        var role = jwt.getClaimAsString("role");
        return new Requester(UUID.fromString(jwt.getSubject()), "ADMIN".equals(role), "INSTRUCTOR".equals(role));
    }
}
