package cat.salaq.booking.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cat.salaq.booking.identity.EmailVerificationRequested;
import cat.salaq.booking.identity.domain.Email;
import cat.salaq.booking.identity.domain.Role;
import cat.salaq.booking.identity.domain.User;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class EmailVerificationAndLimiterTest {

    private static final Instant NOW = Instant.parse("2027-01-10T10:00:00Z");
    private static final String PASSWORD = "a-long-enough-password";

    private final IdentityFakes.Users users = new IdentityFakes.Users();
    private final IdentityFakes.Hasher hasher = new IdentityFakes.Hasher();
    private final List<Object> events = new ArrayList<>();
    private Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    /** A service reading the clock field at call time, so tests can move time. */
    private EmailVerificationService verification() {
        return new EmailVerificationService(
                new IdentityFakes.VerificationStore(), users, events::add, new Clock() {
                    public java.time.ZoneId getZone() { return ZoneOffset.UTC; }
                    public Clock withZone(java.time.ZoneId zone) { return this; }
                    public Instant instant() { return clock.instant(); }
                });
    }

    private String lastToken() {
        return ((EmailVerificationRequested) events.get(events.size() - 1)).token();
    }

    // --- verification -------------------------------------------------------------

    @Test
    void registeringCreatesAnUnverifiedClientAndAsksForTheEmail() {
        var verification = verification();
        var id = new RegisterUserService(users, hasher, clock, verification)
                .register(new RegisterUserCommand("ana@example.com", "Ana", "Test", "600123123", PASSWORD, true));

        assertThat(users.stored.get(id).emailVerified()).isFalse();
        assertThat(events).hasSize(1);
        assertThat(lastToken()).isNotBlank();
    }

    @Test
    void theLinkVerifiesTheAccountOnceAndOnlyOnce() {
        var verification = verification();
        var id = new RegisterUserService(users, hasher, clock, verification)
                .register(new RegisterUserCommand("ana@example.com", "Ana", "Test", "600123123", PASSWORD, true));
        var token = lastToken();

        verification.verify(token);

        assertThat(users.stored.get(id).emailVerified()).isTrue();
        assertThatThrownBy(() -> verification.verify(token)).isInstanceOf(InvalidVerificationTokenException.class);
    }

    @Test
    void anUnknownOrExpiredLinkIsRejected() {
        var verification = verification();
        new RegisterUserService(users, hasher, clock, verification)
                .register(new RegisterUserCommand("ana@example.com", "Ana", "Test", "600123123", PASSWORD, true));
        var token = lastToken();

        assertThatThrownBy(() -> verification.verify("nonsense")).isInstanceOf(InvalidVerificationTokenException.class);
        clock = Clock.fixed(NOW.plus(Duration.ofHours(25)), ZoneOffset.UTC);
        assertThatThrownBy(() -> verification.verify(token)).isInstanceOf(InvalidVerificationTokenException.class);
    }

    @Test
    void resendingIsLimitedToOneAMinuteAndReplacesTheOldLink() {
        var verification = verification();
        var id = new RegisterUserService(users, hasher, clock, verification)
                .register(new RegisterUserCommand("ana@example.com", "Ana", "Test", "600123123", PASSWORD, true));
        var first = lastToken();

        assertThatThrownBy(() -> verification.resend(id)).isInstanceOf(TooManyAttemptsException.class);

        clock = Clock.fixed(NOW.plusSeconds(61), ZoneOffset.UTC);
        verification.resend(id);
        assertThat(events).hasSize(2);
        assertThatThrownBy(() -> verification.verify(first)).isInstanceOf(InvalidVerificationTokenException.class);
        verification.verify(lastToken());
        assertThat(users.stored.get(id).emailVerified()).isTrue();
    }

    @Test
    void anAdminCreatedAccountIsVerifiedFromTheStartAndSendsNoEmail() {
        var id = new CreateUserByAdminService(users, hasher, clock)
                .create("staff@example.com", "Staff", "Member", "600123123", PASSWORD, Role.INSTRUCTOR);

        var user = users.stored.get(id);
        assertThat(user.emailVerified()).isTrue();
        assertThat(user.role()).isEqualTo(Role.INSTRUCTOR);
        assertThat(events).isEmpty();
        assertThatThrownBy(() -> new CreateUserByAdminService(users, hasher, clock)
                        .create("STAFF@example.com", "Again", "Member", "600123123", PASSWORD, Role.CLIENT))
                .isInstanceOf(EmailAlreadyRegisteredException.class);
    }

    @Test
    void theBootstrapAdminIsVerified() {
        assertThat(User.admin(new Email("a@example.com"), "A", "Test", "h", NOW).emailVerified()).isTrue();
    }

    // --- login limiter ------------------------------------------------------------

    @Test
    void fiveWrongPasswordsLockTheEmailEvenForTheRightOne() {
        var limiter = new LoginAttemptLimiter(clock);
        var login = new LoginService(users, hasher, new IdentityFakes.Tokens(), limiter);
        new RegisterUserService(users, hasher, clock, verification())
                .register(new RegisterUserCommand("ana@example.com", "Ana", "Test", "600123123", PASSWORD, true));

        for (int i = 0; i < 5; i++) {
            assertThatThrownBy(() -> login.login(new LoginCommand("ana@example.com", "wrong-password-here")))
                    .isInstanceOf(InvalidCredentialsException.class);
        }

        assertThatThrownBy(() -> login.login(new LoginCommand("ANA@example.com", PASSWORD)))
                .isInstanceOfSatisfying(TooManyAttemptsException.class, e -> assertThat(e.retryAfterSeconds()).isBetween(1L, 901L));
    }

    @Test
    void theLockEndsAndASuccessfulLoginForgetsPastFailures() {
        var limiter = new LoginAttemptLimiter(clock);
        for (int i = 0; i < 5; i++) {
            limiter.recordFailure("ana@example.com");
        }
        assertThatThrownBy(() -> limiter.checkAllowed("ana@example.com")).isInstanceOf(TooManyAttemptsException.class);

        var later = new LoginAttemptLimiter(Clock.fixed(NOW.plus(Duration.ofMinutes(16)), ZoneOffset.UTC));
        later.recordFailure("x@example.com");
        later.recordSuccess("x@example.com");
        for (int i = 0; i < 4; i++) {
            later.recordFailure("x@example.com");
        }
        later.checkAllowed("x@example.com"); // four failures since the success: not locked
    }

    @Test
    void unknownEmailsAreCountedToo() {
        var limiter = new LoginAttemptLimiter(clock);
        var login = new LoginService(users, hasher, new IdentityFakes.Tokens(), limiter);
        for (int i = 0; i < 5; i++) {
            assertThatThrownBy(() -> login.login(new LoginCommand("ghost@example.com", "whatever-password")))
                    .isInstanceOf(InvalidCredentialsException.class);
        }

        assertThatThrownBy(() -> login.login(new LoginCommand("ghost@example.com", "whatever-password")))
                .isInstanceOf(TooManyAttemptsException.class);
    }

    // --- change password ----------------------------------------------------------

    @Test
    void changingThePasswordNeedsTheCurrentOneAndTheNewOneMustBeStrongEnough() {
        var id = new RegisterUserService(users, hasher, clock, verification())
                .register(new RegisterUserCommand("ana@example.com", "Ana", "Test", "600123123", PASSWORD, true));
        var change = new ChangePasswordService(users, hasher, new LoginAttemptLimiter(clock));

        assertThatThrownBy(() -> change.change(id, "wrong-current-password", "another-long-password"))
                .isInstanceOf(cat.salaq.booking.identity.domain.RuleViolationException.class);
        assertThatThrownBy(() -> change.change(id, PASSWORD, "short"))
                .isInstanceOf(cat.salaq.booking.identity.domain.RuleViolationException.class);

        change.change(id, PASSWORD, "another-long-password");
        var login = new LoginService(users, hasher, new IdentityFakes.Tokens(), new LoginAttemptLimiter(clock));
        login.login(new LoginCommand("ana@example.com", "another-long-password"));
        assertThatThrownBy(() -> login.login(new LoginCommand("ana@example.com", PASSWORD)))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void guessingTheCurrentPasswordIsLimited() {
        var id = new RegisterUserService(users, hasher, clock, verification())
                .register(new RegisterUserCommand("ana@example.com", "Ana", "Test", "600123123", PASSWORD, true));
        var change = new ChangePasswordService(users, hasher, new LoginAttemptLimiter(clock));
        for (int i = 0; i < 5; i++) {
            assertThatThrownBy(() -> change.change(id, "wrong-current-password", "another-long-password"))
                    .isInstanceOf(cat.salaq.booking.identity.domain.RuleViolationException.class);
        }

        assertThatThrownBy(() -> change.change(id, PASSWORD, "another-long-password"))
                .isInstanceOf(TooManyAttemptsException.class);
    }
}
