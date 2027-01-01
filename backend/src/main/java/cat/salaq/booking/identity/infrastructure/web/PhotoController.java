package cat.salaq.booking.identity.infrastructure.web;

import cat.salaq.booking.identity.application.NotFoundException;
import cat.salaq.booking.identity.application.ProfilePhotoService;
import cat.salaq.booking.identity.application.CurrentUserService;
import cat.salaq.booking.identity.application.UserProfile;
import cat.salaq.booking.identity.domain.Role;
import cat.salaq.booking.identity.domain.UserId;
import java.io.IOException;
import java.time.Duration;
import java.util.Optional;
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

/**
 * Profile photos. Uploading and removing are for the signed-in person; reading is open at the
 * HTTP level because instructors' photos are public, and the service decides who may see the rest.
 */
@RestController
class PhotoController {

    private final ProfilePhotoService photos;
    private final CurrentUserService currentUser;

    PhotoController(ProfilePhotoService photos, CurrentUserService currentUser) {
        this.photos = photos;
        this.currentUser = currentUser;
    }

    /** Replaces the photo; answers with the profile, which carries the new photo version. */
    @PutMapping("/api/me/photo")
    UserProfile upload(@AuthenticationPrincipal Jwt jwt, @RequestPart("file") MultipartFile file) throws IOException {
        var id = new UserId(UUID.fromString(jwt.getSubject()));
        photos.replace(id, file.getBytes());
        return currentUser.profileOf(id);
    }

    @DeleteMapping("/api/me/photo")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(@AuthenticationPrincipal Jwt jwt) {
        photos.remove(new UserId(UUID.fromString(jwt.getSubject())));
    }

    @GetMapping("/api/users/{id}/photo")
    ResponseEntity<byte[]> photo(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        var owner = new UserId(id);
        var viewer = Optional.ofNullable(jwt).map(token -> new ProfilePhotoService.Viewer(
                UUID.fromString(token.getSubject()), Role.valueOf(token.getClaimAsString("role"))));
        var stored = photos.view(owner, viewer).orElseThrow(() -> new NotFoundException("No photo"));
        // The address carries the version, so a cached copy is never stale.
        var cache = CacheControl.maxAge(Duration.ofDays(365)).immutable();
        cache = photos.isPublic(owner) ? cache.cachePublic() : cache.cachePrivate();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(stored.contentType()))
                .cacheControl(cache)
                .body(stored.bytes());
    }
}
