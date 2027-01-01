package cat.salaq.booking.identity.application;

import java.time.Instant;

/** A signed token proving who the caller is, valid until {@code expiresAt}. */
public record AccessToken(String value, Instant expiresAt, cat.salaq.booking.identity.domain.UserId userId) {}
