package cat.salaq.booking.identity.application;

/**
 * Input of the self-registration use case.
 *
 * @param phone optional
 * @param acceptsPrivacyPolicy must be true (GDPR consent)
 */
public record RegisterUserCommand(
        String email,
        String firstName,
        String lastName,
        String phone,
        String password,
        boolean acceptsPrivacyPolicy) {}
