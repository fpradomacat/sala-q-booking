package cat.salaq.booking.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cat.salaq.booking.identity.domain.Email;
import cat.salaq.booking.identity.domain.Role;
import cat.salaq.booking.identity.domain.RuleViolationException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class RegisterUserServiceTest {

    private static final Instant NOW = Instant.parse("2027-01-10T10:00:00Z");

    private final IdentityFakes.Users users = new IdentityFakes.Users();
    private final RegisterUserService service =
            new RegisterUserService(
                    users, new IdentityFakes.Hasher(), Clock.fixed(NOW, ZoneOffset.UTC), IdentityFakes.verification(users, Clock.fixed(NOW, ZoneOffset.UTC)));

    private static RegisterUserCommand command(String email, String password, boolean consent) {
        return new RegisterUserCommand(email, "Ana García", "Test", "600123123", password, consent);
    }

    @Test
    void registersAClientWithHashedPasswordAndConsent() {
        var id = service.register(command("Ana@Example.com", "a-long-enough-password", true));

        var user = users.stored.get(id);
        assertThat(user.role()).isEqualTo(Role.CLIENT);
        assertThat(user.email()).isEqualTo(new Email("ana@example.com"));
        assertThat(user.passwordHash()).isNotEqualTo("a-long-enough-password");
        assertThat(user.consent().acceptedAt()).isEqualTo(NOW);
        assertThat(user.consent().policyVersion()).isEqualTo(RegisterUserService.CURRENT_POLICY_VERSION);
    }

    @Test
    void rejectsADuplicateEmailEvenWithDifferentCase() {
        service.register(command("ana@example.com", "a-long-enough-password", true));

        assertThatThrownBy(() -> service.register(command("ANA@example.com", "another-long-password", true)))
                .isInstanceOf(EmailAlreadyRegisteredException.class);
        assertThat(users.stored).hasSize(1);
    }

    @Test
    void rejectsRegistrationWithoutAcceptingThePrivacyPolicy() {
        assertThatThrownBy(() -> service.register(command("ana@example.com", "a-long-enough-password", false)))
                .isInstanceOf(RuleViolationException.class)
                .hasMessageContaining("privacy policy");
        assertThat(users.stored).isEmpty();
    }

    @Test
    void rejectsAWeakPassword() {
        assertThatThrownBy(() -> service.register(command("ana@example.com", "short", true)))
                .isInstanceOf(RuleViolationException.class);
        assertThat(users.stored).isEmpty();
    }

    @Test
    void rejectsAMalformedEmail() {
        assertThatThrownBy(() -> service.register(command("not-an-email", "a-long-enough-password", true)))
                .isInstanceOf(RuleViolationException.class);
    }
}
