package cat.salaq.booking.identity;

import java.util.UUID;

/**
 * Published when a person asked to reset their password. The notifications module turns it into
 * a message with the link; {@code token} is the secret in that link, so never log it.
 */
public record PasswordResetRequested(UUID userId, String email, String firstName, String language, String token) {}
