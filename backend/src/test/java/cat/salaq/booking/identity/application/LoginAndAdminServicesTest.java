package cat.salaq.booking.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cat.salaq.booking.identity.domain.Role;
import cat.salaq.booking.identity.domain.UserId;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class LoginAndAdminServicesTest {

    private static final Instant NOW = Instant.parse("2027-01-10T10:00:00Z");
    private static final String PASSWORD = "a-long-enough-password";

    private final IdentityFakes.Users users = new IdentityFakes.Users();
    private final IdentityFakes.Hasher hasher = new IdentityFakes.Hasher();
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    private LoginService login;
    private UserId anaId;

    @BeforeEach
    void setUp() {
        anaId =
                new RegisterUserService(users, hasher, clock, IdentityFakes.verification(users, clock))
                        .register(new RegisterUserCommand("ana@example.com", "Ana", "Test", "600123123", PASSWORD, true));
        login = new LoginService(users, hasher, new IdentityFakes.Tokens(), new LoginAttemptLimiter(clock));
        hasher.matchCalls = 0;
    }

    @Test
    void loginWithTheRightPasswordReturnsAToken() {
        var token = login.login(new LoginCommand("Ana@example.com", PASSWORD));

        assertThat(token.value()).isEqualTo("token-for-" + anaId.value());
    }

    @Test
    void loginWithAWrongPasswordFailsWithAGenericError() {
        assertThatThrownBy(() -> login.login(new LoginCommand("ana@example.com", "wrong-password-here")))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage("Invalid credentials");
    }

    @Test
    void loginWithAnUnknownEmailFailsWithTheSameError() {
        assertThatThrownBy(() -> login.login(new LoginCommand("nobody@example.com", PASSWORD)))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage("Invalid credentials");
    }

    @Test
    void loginWithAnUnknownEmailStillComparesAHash() {
        assertThatThrownBy(() -> login.login(new LoginCommand("nobody@example.com", PASSWORD)))
                .isInstanceOf(InvalidCredentialsException.class);

        // Skipping the comparison would make unknown e-mails measurably faster to reject.
        assertThat(hasher.matchCalls).isEqualTo(1);
    }

    @Test
    void loginWithMalformedInputFailsWithTheSameError() {
        assertThatThrownBy(() -> login.login(new LoginCommand("not-an-email", PASSWORD)))
                .isInstanceOf(InvalidCredentialsException.class);
        assertThatThrownBy(() -> login.login(new LoginCommand(null, null)))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void currentUserSeesTheirProfileWithoutTheHash() {
        var profile = new CurrentUserService(users, new IdentityFakes.Photos()).profileOf(anaId);

        assertThat(profile.email()).isEqualTo("ana@example.com");
        assertThat(profile.role()).isEqualTo(Role.CLIENT);
        assertThat(profile.toString()).doesNotContain("hashed:");
    }

    @Test
    void currentUserFailsWhenTheAccountNoLongerExists() {
        var service = new CurrentUserService(users, new IdentityFakes.Photos());

        assertThatThrownBy(() -> service.profileOf(new UserId(UUID.randomUUID())))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void bootstrapCreatesTheFirstAdminOnlyOnce() {
        var bootstrap = new BootstrapAdminService(users, hasher, clock);

        bootstrap.ensureAdmin("admin@example.com", "a-long-admin-password");
        bootstrap.ensureAdmin("other-admin@example.com", "a-long-admin-password");

        assertThat(users.stored.values()).filteredOn(u -> u.role() == Role.ADMIN).hasSize(1);
        assertThat(users.existsByRole(Role.ADMIN)).isTrue();
    }
}
