package cat.salaq.booking.identity.infrastructure.security;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Security settings. The signing secret has no default on purpose: the application
 * refuses to start without a strong one, so a weak secret cannot reach production.
 *
 * @param jwtSecret HS256 signing key, at least 32 characters, from the environment
 * @param accessTokenTtl how long an access token stays valid
 * @param issuer value of the {@code iss} claim
 * @param refreshTokenTtl how long a person stays signed in without using the app
 */
@Validated
@ConfigurationProperties("salaq.security")
public record SecurityProperties(
        @NotBlank @Size(min = 32, message = "must have at least 32 characters") String jwtSecret,
        @DefaultValue("30m") Duration accessTokenTtl,
        @DefaultValue("sala-q") String issuer,
        @DefaultValue("30d") Duration refreshTokenTtl) {}
