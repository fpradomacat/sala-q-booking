package cat.salaq.booking.identity.application;

/**
 * Input of the self-registration use case.
 *
 * @param phone optional
 * @param acceptsPrivacyPolicy must be true (GDPR consent)
 * @param language the language the person was using (ca or es); Catalan when absent
 */
public record RegisterUserCommand(
        String email,
        String firstName,
        String lastName,
        String phone,
        String password,
        boolean acceptsPrivacyPolicy,
        String language) {

    public RegisterUserCommand(
            String email, String firstName, String lastName, String phone, String password, boolean acceptsPrivacyPolicy) {
        this(email, firstName, lastName, phone, password, acceptsPrivacyPolicy, null);
    }
}
