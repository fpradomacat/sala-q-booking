package cat.salaq.booking.identity.infrastructure.web;

import cat.salaq.booking.identity.application.ChangePasswordService;
import cat.salaq.booking.identity.application.CurrentUserService;
import cat.salaq.booking.identity.application.UpdateProfileService;
import cat.salaq.booking.identity.application.UserProfile;
import cat.salaq.booking.identity.domain.UserId;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The signed-in user's own profile. */
@RestController
@RequestMapping("/api/me")
class MeController {

    record ChangePasswordRequest(@NotBlank String currentPassword, @NotBlank @Size(max = 200) String newPassword) {}

    record UpdateProfileRequest(
            @NotBlank @Size(max = 100) String firstName,
            @NotBlank @Size(max = 100) String lastName,
            @NotBlank @Size(max = 30) String phone) {}

    record LanguageRequest(@NotBlank @jakarta.validation.constraints.Pattern(regexp = "ca|es") String language) {}

    private final CurrentUserService currentUser;
    private final ChangePasswordService changePassword;
    private final UpdateProfileService updateProfile;

    MeController(
            CurrentUserService currentUser, ChangePasswordService changePassword, UpdateProfileService updateProfile) {
        this.updateProfile = updateProfile;
        this.currentUser = currentUser;
        this.changePassword = changePassword;
    }

    @GetMapping
    UserProfile me(@AuthenticationPrincipal Jwt jwt) {
        return currentUser.profileOf(new UserId(UUID.fromString(jwt.getSubject())));
    }

    @PutMapping
    UserProfile update(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody UpdateProfileRequest request) {
        return updateProfile.update(
                new UserId(UUID.fromString(jwt.getSubject())), request.firstName(), request.lastName(), request.phone());
    }

    @PutMapping("/language")
    UserProfile changeLanguage(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody LanguageRequest request) {
        return updateProfile.changeLanguage(new UserId(UUID.fromString(jwt.getSubject())), request.language());
    }

    @PutMapping("/password")

    @ResponseStatus(HttpStatus.NO_CONTENT)
    void changePassword(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ChangePasswordRequest request) {
        changePassword.change(new UserId(UUID.fromString(jwt.getSubject())), request.currentPassword(), request.newPassword());
    }
}
