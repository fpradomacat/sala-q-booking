package cat.salaq.booking.identity.infrastructure.web;

import cat.salaq.booking.identity.application.EmailVerificationService;
import cat.salaq.booking.identity.application.LoginService;
import cat.salaq.booking.identity.application.RegisterUserService;
import cat.salaq.booking.identity.domain.UserId;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.time.Clock;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Public endpoints to create an account and sign in. */
@RestController
@RequestMapping("/api/auth")
class AuthController {

    private final RegisterUserService registerUser;
    private final LoginService loginService;
    private final EmailVerificationService verification;
    private final Clock clock;

    AuthController(RegisterUserService registerUser, LoginService loginService, EmailVerificationService verification, Clock clock) {
        this.registerUser = registerUser;
        this.loginService = loginService;
        this.verification = verification;
        this.clock = clock;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    RegisterResponse register(@Valid @RequestBody RegisterRequest request) {
        return new RegisterResponse(registerUser.register(request.toCommand()).value());
    }

    record VerifyRequest(@NotBlank String token) {}

    @PostMapping("/verify-email")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void verifyEmail(@Valid @RequestBody VerifyRequest request) {
        verification.verify(request.token());
    }

    @PostMapping("/resend-verification")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void resendVerification(@AuthenticationPrincipal Jwt jwt) {
        verification.resend(new UserId(UUID.fromString(jwt.getSubject())));
    }

    @PostMapping("/login")
    TokenResponse login(@Valid @RequestBody LoginRequest request) {
        var token = loginService.login(request.toCommand());
        long expiresIn = token.expiresAt().getEpochSecond() - clock.instant().getEpochSecond();
        return TokenResponse.bearer(token.value(), expiresIn);
    }
}
