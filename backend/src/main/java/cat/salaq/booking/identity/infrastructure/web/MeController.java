package cat.salaq.booking.identity.infrastructure.web;

import cat.salaq.booking.identity.application.CurrentUserService;
import cat.salaq.booking.identity.application.UserProfile;
import cat.salaq.booking.identity.domain.UserId;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The signed-in user's own profile. */
@RestController
@RequestMapping("/api/me")
class MeController {

    private final CurrentUserService currentUser;

    MeController(CurrentUserService currentUser) {
        this.currentUser = currentUser;
    }

    @GetMapping
    UserProfile me(@AuthenticationPrincipal Jwt jwt) {
        return currentUser.profileOf(new UserId(UUID.fromString(jwt.getSubject())));
    }
}
