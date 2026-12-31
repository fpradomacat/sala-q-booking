package cat.salaq.booking.identity.application;

/** Port: one-way password hashing. */
public interface PasswordHasher {

    String hash(String rawPassword);

    boolean matches(String rawPassword, String hash);
}
