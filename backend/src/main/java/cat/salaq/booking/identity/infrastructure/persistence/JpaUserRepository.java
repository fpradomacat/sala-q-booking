package cat.salaq.booking.identity.infrastructure.persistence;

import cat.salaq.booking.identity.application.EmailAlreadyRegisteredException;
import cat.salaq.booking.identity.application.UserRepository;
import cat.salaq.booking.identity.domain.Consent;
import cat.salaq.booking.identity.domain.Email;
import cat.salaq.booking.identity.domain.Role;
import cat.salaq.booking.identity.domain.User;
import cat.salaq.booking.identity.domain.UserId;
import java.util.List;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;

/** Adapter: implements the {@link UserRepository} port with JPA. */
@Repository
class JpaUserRepository implements UserRepository {

    private final UserJpaRepository jpa;

    JpaUserRepository(UserJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public void save(User user) {
        try {
            // Flush now so a concurrent duplicate e-mail surfaces here, not at commit time.
            jpa.saveAndFlush(toEntity(user));
        } catch (DataIntegrityViolationException e) {
            throw new EmailAlreadyRegisteredException();
        }
    }

    @Override
    public Optional<User> findById(UserId id) {
        return jpa.findById(id.value()).map(JpaUserRepository::toDomain);
    }

    @Override
    public Optional<User> findByEmail(Email email) {
        return jpa.findByEmail(email.value()).map(JpaUserRepository::toDomain);
    }

    @Override
    public boolean existsByEmail(Email email) {
        return jpa.existsByEmail(email.value());
    }

    @Override
    public boolean existsByRole(Role role) {
        return jpa.existsByRole(role);
    }

    @Override
    public List<User> search(String text, Role role, int limit) {
        var needle = text == null ? "" : text.strip().toLowerCase(java.util.Locale.ROOT);
        var page = org.springframework.data.domain.PageRequest.of(0, limit);
        var found = role == null ? jpa.search(needle, page) : jpa.searchByRole(needle, role, page);
        return found.stream().map(JpaUserRepository::toDomain).toList();
    }

    private static UserEntity toEntity(User user) {
        var consent = user.consent();
        return new UserEntity(
                user.id().value(),
                user.email().value(),
                user.firstName(),
                user.lastName(),
                user.phone(),
                user.passwordHash(),
                user.role(),
                consent == null ? null : consent.policyVersion(),
                consent == null ? null : consent.acceptedAt(),
                user.createdAt(),
                user.emailVerified(),
                user.language());
    }

    private static User toDomain(UserEntity e) {
        var consent =
                e.getConsentPolicyVersion() == null
                        ? null
                        : new Consent(e.getConsentPolicyVersion(), e.getConsentAcceptedAt());
        return new User(
                new UserId(e.getId()),
                new Email(e.getEmail()),
                e.getFirstName(),
                e.getLastName(),
                e.getPhone(),
                e.getPasswordHash(),
                e.getRole(),
                consent,
                e.getCreatedAt(),
                e.isEmailVerified(),
                e.getLanguage());
    }
}
