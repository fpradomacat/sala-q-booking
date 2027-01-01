package cat.salaq.booking.identity.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class IdentityDomainTest {

    private static final Instant NOW = Instant.parse("2027-01-10T10:00:00Z");
    private static final Consent CONSENT = new Consent("2027-01", NOW);

    @Test
    void emailIsNormalized() {
        assertThat(new Email("  Ana.Garcia@Example.COM ").value()).isEqualTo("ana.garcia@example.com");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "no-at-sign", "a@b", "a b@c.com", "@c.com", "a@.com "})
    void emailRejectsMalformedAddresses(String value) {
        assertThatThrownBy(() -> new Email(value)).isInstanceOf(RuleViolationException.class);
    }

    @Test
    void emailRejectsAddressesThatAreTooLong() {
        var tooLong = "a".repeat(250) + "@b.cc";

        assertThatThrownBy(() -> new Email(tooLong)).isInstanceOf(RuleViolationException.class);
    }

    @Test
    void passwordNeedsAtLeastTenCharacters() {
        PasswordPolicy.check("a".repeat(10));

        assertThatThrownBy(() -> PasswordPolicy.check("a".repeat(9)))
                .isInstanceOf(RuleViolationException.class);
        assertThatThrownBy(() -> PasswordPolicy.check(null))
                .isInstanceOf(RuleViolationException.class);
    }

    @Test
    void passwordHasAnUpperBound() {
        PasswordPolicy.check("a".repeat(128));

        assertThatThrownBy(() -> PasswordPolicy.check("a".repeat(129)))
                .isInstanceOf(RuleViolationException.class);
    }

    @Test
    void passwordDoesNotRequireSpecialCharacters() {
        PasswordPolicy.check("only lowercase words here");
    }

    @Test
    void selfRegistrationAlwaysCreatesAClientWithConsent() {
        var user =
                User.register(new Email("ana@example.com"), " Ana ", "Test", " 600123123 ", "{hash}", CONSENT, NOW);

        assertThat(user.role()).isEqualTo(Role.CLIENT);
        assertThat(user.displayName()).isEqualTo("Ana Test");
        assertThat(user.phone()).isEqualTo("600123123");
        assertThat(user.consent()).isEqualTo(CONSENT);
        assertThat(user.createdAt()).isEqualTo(NOW);
    }

    @Test
    void selfRegistrationWithoutConsentIsRejected() {
        assertThatThrownBy(
                        () -> User.register(new Email("ana@example.com"), "Ana", "Test", "600123123", "{hash}", null, NOW))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void aNameIsRequired() {
        assertThatThrownBy(
                        () ->
                                User.register(
                                        new Email("ana@example.com"), "   ", "Test", "600123123", "{hash}", CONSENT, NOW))
                .isInstanceOf(RuleViolationException.class);
    }

    @Test
    void adminAccountsAreCreatedWithoutConsent() {
        var admin = User.admin(new Email("admin@example.com"), "Admin", "Test", "{hash}", NOW);

        assertThat(admin.role()).isEqualTo(Role.ADMIN);
        assertThat(admin.consent()).isNull();
    }

    @Test
    void consentNeedsAPolicyVersion() {
        assertThatThrownBy(() -> new Consent(" ", NOW)).isInstanceOf(RuleViolationException.class);
    }

    @Test
    void aNewAccountNeedsALastNameAndShowsFirstThenLast() {
        var email = new Email("ana@example.com");
        for (var missing : new String[] {null, "", "  "}) {
            org.assertj.core.api.Assertions.assertThatThrownBy(
                            () -> User.register(email, "Ana", missing, "600123123", "{hash}", CONSENT, NOW))
                    .isInstanceOf(RuleViolationException.class);
            org.assertj.core.api.Assertions.assertThatThrownBy(
                            () -> User.createdByAdmin(email, "Ana", missing, "600123123", "{hash}", Role.CLIENT, NOW))
                    .isInstanceOf(RuleViolationException.class);
        }

        var user = User.register(email, " Ana ", " García López ", "600123123", "{hash}", CONSENT, NOW);

        assertThat(user.firstName()).isEqualTo("Ana");
        assertThat(user.lastName()).isEqualTo("García López");
        assertThat(user.displayName()).isEqualTo("Ana García López");
    }

    @Test
    void thePhoneIsRequiredForNewAccountsAndProfileEdits() {
        var email = new Email("ana@example.com");
        for (var missing : new String[] {null, "", "  "}) {
            assertThatThrownBy(() -> User.register(email, "Ana", "García", missing, "{hash}", CONSENT, NOW))
                    .isInstanceOf(RuleViolationException.class);
            assertThatThrownBy(() -> User.createdByAdmin(email, "Ana", "García", missing, "{hash}", Role.CLIENT, NOW))
                    .isInstanceOf(RuleViolationException.class);
        }
        var user = User.register(email, "Ana", "García", "600123123", "{hash}", CONSENT, NOW);

        assertThatThrownBy(() -> user.withDetails("Ana", "García", " ")).isInstanceOf(RuleViolationException.class);
        assertThatThrownBy(() -> user.withDetails("Ana", "", "600123123")).isInstanceOf(RuleViolationException.class);
        var edited = user.withDetails(" Anna ", " Pérez Soler ", " 611222333 ");

        assertThat(edited.displayName()).isEqualTo("Anna Pérez Soler");
        assertThat(edited.phone()).isEqualTo("611222333");
        assertThat(edited.id()).isEqualTo(user.id());
        assertThat(edited.email()).isEqualTo(user.email());
    }
}
