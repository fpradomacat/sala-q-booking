package cat.salaq.booking.identity.infrastructure.security;

import cat.salaq.booking.identity.application.AccessTokenIssuer;
import cat.salaq.booking.identity.application.RefreshSessionService;
import cat.salaq.booking.identity.application.RefreshTokens;
import cat.salaq.booking.identity.application.UserRepository;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Wires the refresh use cases with the configured lifetime. */
@Configuration
class RefreshSessionConfig {

    @Bean
    RefreshSessionService refreshSessionService(
            RefreshTokens tokens, UserRepository users, AccessTokenIssuer issuer, Clock clock, SecurityProperties properties) {
        return new RefreshSessionService(tokens, users, issuer, clock, properties.refreshTokenTtl());
    }
}
