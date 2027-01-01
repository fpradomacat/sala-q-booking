package cat.salaq.booking.identity.infrastructure.security;

import cat.salaq.booking.identity.application.AccessToken;
import cat.salaq.booking.identity.application.AccessTokenIssuer;
import cat.salaq.booking.identity.domain.User;
import java.time.Clock;
import java.time.Instant;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

/** Adapter: issues signed JWTs. The subject is the user id; the role travels as a claim. */
@Component
class JwtAccessTokenIssuer implements AccessTokenIssuer {

    static final String ROLE_CLAIM = "role";

    private final JwtEncoder encoder;
    private final SecurityProperties properties;
    private final Clock clock;

    JwtAccessTokenIssuer(JwtEncoder encoder, SecurityProperties properties, Clock clock) {
        this.encoder = encoder;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    public AccessToken issue(User user) {
        Instant issuedAt = clock.instant();
        Instant expiresAt = issuedAt.plus(properties.accessTokenTtl());
        var claims =
                JwtClaimsSet.builder()
                        .issuer(properties.issuer())
                        .subject(user.id().value().toString())
                        .issuedAt(issuedAt)
                        .expiresAt(expiresAt)
                        .claim(ROLE_CLAIM, user.role().name())
                        .build();
        var header = JwsHeader.with(MacAlgorithm.HS256).build();
        var token = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new AccessToken(token, expiresAt, user.id());
    }
}
