package cat.salaq.booking.identity.infrastructure.web;

import cat.salaq.booking.identity.application.EmailVerificationService;
import cat.salaq.booking.identity.application.AccessToken;
import cat.salaq.booking.identity.application.LoginService;
import cat.salaq.booking.identity.application.RefreshSessionService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import cat.salaq.booking.identity.application.PasswordResetService;
import cat.salaq.booking.identity.application.RegisterUserService;
import cat.salaq.booking.identity.domain.UserId;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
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
    private final PasswordResetService passwordReset;
    private final Clock clock;
    private final RefreshSessionService sessions;
    private final boolean secureCookie;

    AuthController(
            RegisterUserService registerUser,
            LoginService loginService,
            EmailVerificationService verification,
            PasswordResetService passwordReset,
            Clock clock,
            RefreshSessionService sessions,
            @org.springframework.beans.factory.annotation.Value("${salaq.public-url}") String publicUrl) {
        this.sessions = sessions;
        this.secureCookie = publicUrl.startsWith("https://");
        this.passwordReset = passwordReset;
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

    record ForgotRequest(@NotBlank @Size(max = 254) String email) {}

    record ResetRequest(@NotBlank String token, @NotBlank @Size(max = 200) String newPassword) {}

    /** Always 204, whether or not the address has an account. */
    @PostMapping("/forgot-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void forgotPassword(@Valid @RequestBody ForgotRequest request) {
        passwordReset.request(request.email());
    }

    @PostMapping("/reset-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void resetPassword(@Valid @RequestBody ResetRequest request) {
        passwordReset.reset(request.token(), request.newPassword());
    }

    @PostMapping("/resend-verification")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void resendVerification(@AuthenticationPrincipal Jwt jwt) {
        verification.resend(new UserId(UUID.fromString(jwt.getSubject())));
    }

    static final String REFRESH_COOKIE = "sala_q_refresh";
    private static final String COOKIE_PATH = "/api/auth";

    @PostMapping("/login")
    ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request) {
        var token = loginService.login(request.toCommand());
        var refresh = sessions.start(token.userId());
        return withRefreshCookie(token, refresh);
    }

    /** Exchanges the refresh cookie for a new access token (and a new cookie). */
    @PostMapping("/refresh")
    ResponseEntity<TokenResponse> refresh(
            @org.springframework.web.bind.annotation.CookieValue(name = REFRESH_COOKIE, required = false) String cookie) {
        var refreshed = sessions.refresh(cookie);
        return withRefreshCookie(refreshed.access(), refreshed.refreshToken());
    }

    @PostMapping("/logout")
    ResponseEntity<Void> logout(
            @org.springframework.web.bind.annotation.CookieValue(name = REFRESH_COOKIE, required = false) String cookie) {
        sessions.end(cookie);
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, clearedRefreshCookie().toString())
                .build();
    }

    private ResponseEntity<TokenResponse> withRefreshCookie(AccessToken token, String refresh) {
        long expiresIn = token.expiresAt().getEpochSecond() - clock.instant().getEpochSecond();
        // HttpOnly: scripts cannot read it. SameSite=Strict and a path of its own: other sites and
        // other endpoints never send it.
        var cookie = ResponseCookie.from(REFRESH_COOKIE, refresh)
                .httpOnly(true)
                .secure(secureCookie)
                .sameSite("Strict")
                .path(COOKIE_PATH)
                .maxAge(sessions.lifetime())
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(TokenResponse.bearer(token.value(), expiresIn));
    }

    static ResponseCookie clearedRefreshCookie() {
        return ResponseCookie.from(REFRESH_COOKIE, "")
                .httpOnly(true)
                .sameSite("Strict")
                .path(COOKIE_PATH)
                .maxAge(0)
                .build();
    }
}
