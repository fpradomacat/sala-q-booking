package cat.salaq.booking.identity.infrastructure.security;

import cat.salaq.booking.identity.application.PasswordHasher;
import java.util.Map;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Hashes passwords with Argon2id, using the OWASP minimum parameters
 * (19 MiB of memory, 2 iterations, 1 lane).
 *
 * <p>Hashes are stored with an id prefix such as {@code {argon2id}...}. That lets the
 * parameters or the algorithm change later while old hashes keep working.
 */
@Component
class Argon2PasswordHasher implements PasswordHasher {

    private static final String CURRENT = "argon2id";
    private static final int SALT_BYTES = 16;
    private static final int HASH_BYTES = 32;
    private static final int PARALLELISM = 1;
    private static final int MEMORY_KIB = 19_456;
    private static final int ITERATIONS = 2;

    private final PasswordEncoder encoder =
            new DelegatingPasswordEncoder(
                    CURRENT,
                    Map.of(
                            CURRENT,
                            new Argon2PasswordEncoder(
                                    SALT_BYTES, HASH_BYTES, PARALLELISM, MEMORY_KIB, ITERATIONS),
                            "bcrypt",
                            new BCryptPasswordEncoder()));

    @Override
    public String hash(String rawPassword) {
        return encoder.encode(rawPassword);
    }

    @Override
    public boolean matches(String rawPassword, String hash) {
        return encoder.matches(rawPassword, hash);
    }
}
