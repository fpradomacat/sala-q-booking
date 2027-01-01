package cat.salaq.booking.identity.domain;

import java.time.Instant;
import java.util.Objects;

/**
 * A person who can sign in. Only the minimum personal data is kept (GDPR).
 *
 * @param phone optional; may be {@code null}
 * @param passwordHash already hashed, never the raw password
 * @param consent null for staff accounts created by the system or an admin
 * @param emailVerified whether the person proved they own the address; accounts made by an
 *     administrator start verified, self-registered ones do not
 */
public record User(
        UserId id,
        Email email,
        String displayName,
        String phone,
        String passwordHash,
        Role role,
        Consent consent,
        Instant createdAt,
        boolean emailVerified) {

    private static final int MAX_NAME_LENGTH = 100;
    private static final int MAX_PHONE_LENGTH = 30;

    public User {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(email, "email");
        Objects.requireNonNull(displayName, "displayName");
        Objects.requireNonNull(passwordHash, "passwordHash");
        Objects.requireNonNull(role, "role");
        Objects.requireNonNull(createdAt, "createdAt");
        displayName = displayName.strip();
        if (displayName.isEmpty() || displayName.length() > MAX_NAME_LENGTH) {
            throw new RuleViolationException(
                    "The name must have between 1 and %d characters".formatted(MAX_NAME_LENGTH));
        }
        if (phone != null) {
            phone = phone.strip();
            if (phone.isEmpty()) {
                phone = null;
            } else if (phone.length() > MAX_PHONE_LENGTH) {
                throw new RuleViolationException("The phone number is too long");
            }
        }
    }

    /** A person signing up on their own: always a client, and consent is mandatory. */
    public static User register(
            Email email,
            String displayName,
            String phone,
            String passwordHash,
            Consent consent,
            Instant now) {
        Objects.requireNonNull(consent, "consent");
        return new User(
                UserId.newId(), email, displayName, phone, passwordHash, Role.CLIENT, consent, now, false);
    }

    /** The same person with a different role. */
    public User withRole(Role newRole) {
        return new User(id, email, displayName, phone, passwordHash, newRole, consent, createdAt, emailVerified);
    }

    /** An administrator created by the system (bootstrap), without self-service consent. */
    public static User admin(Email email, String displayName, String passwordHash, Instant now) {
        return new User(UserId.newId(), email, displayName, null, passwordHash, Role.ADMIN, null, now, true);
    }

    /** The same person with a new (already hashed) password. */
    public User withPasswordHash(String newHash) {
        return new User(id, email, displayName, phone, newHash, role, consent, createdAt, emailVerified);
    }

    /** The same person once they have proved they own the address. */
    public User verified() {
        return new User(id, email, displayName, phone, passwordHash, role, consent, createdAt, true);
    }

    /** An account an administrator creates for somebody: trusted, so no e-mail check is needed. */
    public static User createdByAdmin(
            Email email, String displayName, String phone, String passwordHash, Role role, Instant now) {
        return new User(UserId.newId(), email, displayName, phone, passwordHash, role, null, now, true);
    }
}
