package cat.salaq.booking.identity.domain;

/**
 * Rules for choosing a password. Follows current NIST guidance: length matters,
 * composition rules do not. The upper bound only protects the hasher from abuse.
 */
public final class PasswordPolicy {

    public static final int MIN_LENGTH = 10;
    public static final int MAX_LENGTH = 128;

    private PasswordPolicy() {}

    public static void check(String rawPassword) {
        if (rawPassword == null || rawPassword.length() < MIN_LENGTH) {
            throw new RuleViolationException(
                    "The password must have at least %d characters".formatted(MIN_LENGTH));
        }
        if (rawPassword.length() > MAX_LENGTH) {
            throw new RuleViolationException(
                    "The password must have at most %d characters".formatted(MAX_LENGTH));
        }
    }
}
