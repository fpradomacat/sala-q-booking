package cat.salaq.booking.identity.application;

import cat.salaq.booking.identity.domain.Email;
import cat.salaq.booking.identity.domain.Role;
import cat.salaq.booking.identity.domain.User;
import cat.salaq.booking.identity.domain.UserId;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** In-memory fakes of the identity ports, so use cases are tested without Spring. */
final class IdentityFakes {

    private IdentityFakes() {}

    static class Users implements UserRepository {
        final Map<UserId, User> stored = new HashMap<>();

        @Override
        public void save(User user) {
            if (existsByEmail(user.email())) {
                throw new EmailAlreadyRegisteredException();
            }
            stored.put(user.id(), user);
        }

        @Override
        public Optional<User> findById(UserId id) {
            return Optional.ofNullable(stored.get(id));
        }

        @Override
        public Optional<User> findByEmail(Email email) {
            return stored.values().stream().filter(u -> u.email().equals(email)).findFirst();
        }

        @Override
        public boolean existsByEmail(Email email) {
            return findByEmail(email).isPresent();
        }

        @Override
        public boolean existsByRole(Role role) {
            return stored.values().stream().anyMatch(u -> u.role() == role);
        }
    }

    /** Reversible on purpose, so tests can read what was "hashed". Never use outside tests. */
    static class Hasher implements PasswordHasher {
        int matchCalls = 0;

        @Override
        public String hash(String rawPassword) {
            return "hashed:" + rawPassword;
        }

        @Override
        public boolean matches(String rawPassword, String hash) {
            matchCalls++;
            return hash.equals("hashed:" + rawPassword);
        }
    }

    static class Tokens implements AccessTokenIssuer {
        @Override
        public AccessToken issue(User user) {
            return new AccessToken("token-for-" + user.id().value(), Instant.parse("2027-01-10T10:30:00Z"));
        }
    }
}
