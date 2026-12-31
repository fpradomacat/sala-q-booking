package cat.salaq.booking.identity.infrastructure.web;

import cat.salaq.booking.identity.application.LoginService;
import cat.salaq.booking.identity.application.RegisterUserService;
import jakarta.validation.Valid;
import java.time.Clock;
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
    private final Clock clock;

    AuthController(RegisterUserService registerUser, LoginService loginService, Clock clock) {
        this.registerUser = registerUser;
        this.loginService = loginService;
        this.clock = clock;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    RegisterResponse register(@Valid @RequestBody RegisterRequest request) {
        return new RegisterResponse(registerUser.register(request.toCommand()).value());
    }

    @PostMapping("/login")
    TokenResponse login(@Valid @RequestBody LoginRequest request) {
        var token = loginService.login(request.toCommand());
        long expiresIn = token.expiresAt().getEpochSecond() - clock.instant().getEpochSecond();
        return TokenResponse.bearer(token.value(), expiresIn);
    }
}
