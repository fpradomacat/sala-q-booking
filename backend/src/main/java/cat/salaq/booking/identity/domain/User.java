package cat.salaq.booking.identity.domain;

import java.time.Instant;
import java.util.Objects;

/**
 * A person who can sign in. Only the minimum personal data is kept (GDPR).
 *
 * @param lastName required for new accounts; may be empty only for people registered before
 *     first and last names were kept apart
 * @param phone required for new accounts and profile edits; {@code null} only for staff
 *     accounts and people registered before the phone became mandatory
 * @param passwordHash already hashed, never the raw password
 * @param consent null for staff accounts created by the system or an admin
 * @param language {@code ca} or {@code es}: the app's language for this person and the one of their e-mails
 * @param emailVerified whether the person proved they own the address; accounts made by an
 *     administrator start verified, self-registered ones do not
 */
public record User(
        UserId id,
        Email email,
        String firstName,
        String lastName,
        String phone,
        String passwordHash,
        Role role,
        Consent consent,
        Instant createdAt,
        boolean emailVerified,
        String language) {

    public static final String DEFAULT_LANGUAGE = "ca";
    public static final java.util.Set<String> LANGUAGES = java.util.Set.of("ca", "es");
    private static final int MAX_NAME_LENGTH = 100;
    private static final int MAX_PHONE_LENGTH = 30;

    /** A person in the default language (Catalan). */
    public User(
            UserId id,
            Email email,
            String firstName,
            String lastName,
            String phone,
            String passwordHash,
            Role role,
            Consent consent,
            Instant createdAt,
            boolean emailVerified) {
        this(id, email, firstName, lastName, phone, passwordHash, role, consent, createdAt, emailVerified, DEFAULT_LANGUAGE);
    }

    public User {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(email, "email");
        Objects.requireNonNull(firstName, "firstName");
        Objects.requireNonNull(lastName, "lastName");
        Objects.requireNonNull(passwordHash, "passwordHash");
        Objects.requireNonNull(role, "role");
        Objects.requireNonNull(createdAt, "createdAt");
        language = language == null ? DEFAULT_LANGUAGE : language;
        if (!LANGUAGES.contains(language)) {
            throw new RuleViolationException("The language must be one of " + LANGUAGES);
        }
        firstName = firstName.strip();
        lastName = lastName.strip();
        if (firstName.isEmpty() || firstName.length() > MAX_NAME_LENGTH || lastName.length() > MAX_NAME_LENGTH) {
            throw new RuleViolationException(
                    "The first name must have between 1 and %d characters".formatted(MAX_NAME_LENGTH));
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

    /** How the person is shown to others: first name, then last name. */
    public String displayName() {
        return lastName.isEmpty() ? firstName : firstName + " " + lastName;
    }

    private static void requirePhone(String phone) {
        if (phone == null || phone.isBlank()) {
            throw new RuleViolationException("The phone number is required");
        }
    }

    /** The same person with corrected personal details; the last name and phone are required. */
    public User withDetails(String newFirstName, String newLastName, String newPhone) {
        requireLastName(newLastName);
        requirePhone(newPhone);
        return new User(
                id, email, newFirstName, newLastName, newPhone, passwordHash, role, consent, createdAt, emailVerified, language);
    }

    /** The same person using another language (also the one of their e-mails). */
    public User withLanguage(String newLanguage) {
        return new User(id, email, firstName, lastName, phone, passwordHash, role, consent, createdAt, emailVerified, newLanguage);
    }

    private static void requireLastName(String lastName) {
        if (lastName == null || lastName.isBlank()) {
            throw new RuleViolationException("The last name is required");
        }
    }

    /** A person signing up on their own: always a client, and consent is mandatory. */
    public static User register(
            Email email,
            String firstName,
            String lastName,
            String phone,
            String passwordHash,
            Consent consent,
            Instant now) {
        return register(email, firstName, lastName, phone, passwordHash, consent, now, DEFAULT_LANGUAGE);
    }

    public static User register(
            Email email,
            String firstName,
            String lastName,
            String phone,
            String passwordHash,
            Consent consent,
            Instant now,
            String language) {
        Objects.requireNonNull(consent, "consent");
        requireLastName(lastName);
        requirePhone(phone);
        return new User(
                UserId.newId(), email, firstName, lastName, phone, passwordHash, Role.CLIENT, consent, now, false, language);
    }

    /** The same person with a different role. */
    public User withRole(Role newRole) {
        return new User(id, email, firstName, lastName, phone, passwordHash, newRole, consent, createdAt, emailVerified, language);
    }

    /** An administrator created by the system (bootstrap), without self-service consent. */
    public static User admin(Email email, String firstName, String lastName, String passwordHash, Instant now) {
        return new User(UserId.newId(), email, firstName, lastName, null, passwordHash, Role.ADMIN, null, now, true);
    }

    /** The same person with a new (already hashed) password. */
    public User withPasswordHash(String newHash) {
        return new User(id, email, firstName, lastName, phone, newHash, role, consent, createdAt, emailVerified, language);
    }

    /** The same person once they have proved they own the address. */
    public User verified() {
        return new User(id, email, firstName, lastName, phone, passwordHash, role, consent, createdAt, true, language);
    }

    /** An account an administrator creates for somebody: trusted, so no e-mail check is needed. */
    public static User createdByAdmin(
            Email email, String firstName, String lastName, String phone, String passwordHash, Role role, Instant now) {
        requireLastName(lastName);
        requirePhone(phone);
        return new User(UserId.newId(), email, firstName, lastName, phone, passwordHash, role, null, now, true);
    }
}
