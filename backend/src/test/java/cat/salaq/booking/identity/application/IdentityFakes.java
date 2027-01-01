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
            // Like the unique constraint: the e-mail may only belong to the user being saved.
            var owner = findByEmail(user.email());
            if (owner.isPresent() && !owner.get().id().equals(user.id())) {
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
        public java.util.List<User> search(String text, Role role, int limit) {
            var needle = text == null ? "" : text.strip().toLowerCase();
            return stored.values().stream()
                    .filter(u -> role == null || u.role() == role)
                    .filter(u -> u.email().value().toLowerCase().contains(needle) || u.displayName().toLowerCase().contains(needle))
                    .sorted(java.util.Comparator.comparing(u -> u.email().value()))
                    .limit(limit)
                    .toList();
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

    /** In-memory verification tokens. */
    static class VerificationStore implements VerificationTokens {
        final java.util.Map<String, Stored> stored = new java.util.HashMap<>();

        @Override
        public void save(String tokenHash, UserId userId, java.time.Instant createdAt, java.time.Instant expiresAt) {
            stored.put(tokenHash, new Stored(userId, createdAt, expiresAt));
        }

        @Override
        public Optional<Stored> find(String tokenHash) {
            return Optional.ofNullable(stored.get(tokenHash));
        }

        @Override
        public Optional<java.time.Instant> latestCreatedAt(UserId userId) {
            return stored.values().stream()
                    .filter(t -> t.userId().equals(userId))
                    .map(Stored::createdAt)
                    .max(java.util.Comparator.naturalOrder());
        }

        @Override
        public void deleteAllFor(UserId userId) {
            stored.values().removeIf(t -> t.userId().equals(userId));
        }
    }

    /** A verification service whose published events (with the secret token) land in {@code events}. */
    static EmailVerificationService verification(Users users, java.time.Clock clock, java.util.List<Object> events) {
        return new EmailVerificationService(new VerificationStore(), users, events::add, clock);
    }

    static EmailVerificationService verification(Users users, java.time.Clock clock) {
        return verification(users, clock, new java.util.ArrayList<>());
    }

    /** In-memory password reset tokens. */
    static class ResetStore implements PasswordResetTokens {
        final java.util.Map<String, Stored> stored = new java.util.HashMap<>();

        @Override
        public void save(String tokenHash, UserId userId, java.time.Instant createdAt, java.time.Instant expiresAt) {
            stored.put(tokenHash, new Stored(userId, expiresAt));
        }

        @Override
        public Optional<Stored> find(String tokenHash) {
            return Optional.ofNullable(stored.get(tokenHash));
        }

        @Override
        public void deleteAllFor(UserId userId) {
            stored.values().removeIf(t -> t.userId().equals(userId));
        }
    }
}
