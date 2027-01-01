package cat.salaq.booking.identity;

import java.util.UUID;

/**
 * Published when a person must confirm their e-mail address. The notifications module turns it
 * into a message with the link; {@code token} is the secret in that link, so never log it.
 */
public record EmailVerificationRequested(UUID userId, String email, String firstName, String language, String token) {}
