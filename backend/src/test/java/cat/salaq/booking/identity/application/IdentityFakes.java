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

    /** Puts a user with this role in the store and returns their id. */
    static cat.salaq.booking.identity.domain.UserId addUser(Users users, String email, cat.salaq.booking.identity.domain.Role role) {
        var clock = java.time.Clock.fixed(java.time.Instant.parse("2027-01-01T10:00:00Z"), java.time.ZoneOffset.UTC);
        var id =
                new RegisterUserService(users, new Hasher(), clock, verification(users, clock))
                        .register(new RegisterUserCommand(email, "Pat", "Test", "600123123", "a-long-enough-password", true));
        users.save(users.stored.get(id).withRole(role));
        return id;
    }

    static class Photos implements UserPhotos {
        final java.util.Map<java.util.UUID, Stored> stored = new java.util.HashMap<>();

        @Override
        public void save(UserId userId, byte[] bytes, String contentType, java.time.Instant now) {
            stored.put(userId.value(), new Stored(bytes, contentType, now.toEpochMilli()));
        }

        @Override
        public java.util.Optional<Stored> find(UserId userId) {
            return java.util.Optional.ofNullable(stored.get(userId.value()));
        }

        @Override
        public void delete(UserId userId) {
            stored.remove(userId.value());
        }

        @Override
        public java.util.Map<java.util.UUID, Long> versions(java.util.Collection<java.util.UUID> userIds) {
            var result = new java.util.HashMap<java.util.UUID, Long>();
            userIds.stream().filter(stored::containsKey).forEach(id -> result.put(id, stored.get(id).version()));
            return result;
        }
    }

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
            return new AccessToken("token-for-" + user.id().value(), Instant.parse("2027-01-10T10:30:00Z"), user.id());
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

    static class RefreshStore implements RefreshTokens {
        final java.util.Map<String, Stored> stored = new java.util.HashMap<>();

        @Override
        public void save(String tokenHash, UserId userId, java.time.Instant createdAt, java.time.Instant expiresAt) {
            stored.put(tokenHash, new Stored(userId, expiresAt, null));
        }

        @Override
        public Optional<Stored> find(String tokenHash) {
            return Optional.ofNullable(stored.get(tokenHash));
        }

        @Override
        public boolean markReplaced(String tokenHash, java.time.Instant at) {
            var current = stored.get(tokenHash);
            if (current == null || current.replacedAt() != null) {
                return false;
            }
            stored.put(tokenHash, new Stored(current.userId(), current.expiresAt(), at));
            return true;
        }

        @Override
        public void delete(String tokenHash) {
            stored.remove(tokenHash);
        }

        @Override
        public void deleteAllFor(UserId userId) {
            stored.values().removeIf(t -> t.userId().equals(userId));
        }

        @Override
        public void deleteExpiredBefore(java.time.Instant instant) {
            stored.values().removeIf(t -> t.expiresAt().isBefore(instant));
        }
    }
}
