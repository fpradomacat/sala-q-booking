package cat.salaq.booking.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cat.salaq.booking.identity.PasswordResetRequested;
import cat.salaq.booking.identity.domain.RuleViolationException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PasswordResetServiceTest {

    private static final String PASSWORD = "correct-horse-battery";

    private final IdentityFakes.Users users = new IdentityFakes.Users();
    private final IdentityFakes.Hasher hasher = new IdentityFakes.Hasher();
    private final List<Object> events = new ArrayList<>();
    private Clock clock = Clock.fixed(Instant.parse("2027-01-10T10:00:00Z"), ZoneOffset.UTC);
    private PasswordResetService service;
    private cat.salaq.booking.identity.domain.UserId ana;

    @BeforeEach
    void setUp() {
        ana = new RegisterUserService(users, hasher, clock, IdentityFakes.verification(users, clock))
                .register(new RegisterUserCommand("ana@example.com", "Ana", "Test", "600123123", PASSWORD, true));
        service = newService();
    }

    private PasswordResetService newService() {
        return new PasswordResetService(
                new IdentityFakes.ResetStore(), users, hasher, new LoginAttemptLimiter(clock), events::add, clock, refresh);
    }

    private final IdentityFakes.RefreshStore refresh = new IdentityFakes.RefreshStore();

    private String lastToken() {
        return events.stream()
                .filter(PasswordResetRequested.class::isInstance)
                .map(e -> ((PasswordResetRequested) e).token())
                .reduce((a, b) -> b)
                .orElseThrow();
    }

    @Test
    void aKnownAddressGetsALinkAndChoosesANewPassword() {
        service.request("Ana@Example.com");

        service.reset(lastToken(), "a-brand-new-password");

        var login = new LoginService(users, hasher, new IdentityFakes.Tokens(), new LoginAttemptLimiter(clock));
        login.login(new LoginCommand("ana@example.com", "a-brand-new-password"));
        assertThatThrownBy(() -> login.login(new LoginCommand("ana@example.com", PASSWORD)))
                .isInstanceOf(InvalidCredentialsException.class);
        assertThat(users.findById(ana).orElseThrow().emailVerified()).isTrue();
    }

    @Test
    void anUnknownOrMalformedAddressLooksTheSameAndSendsNothing() {
        service.request("nobody@example.com");
        service.request("not-an-email");

        assertThat(events).isEmpty();
    }

    @Test
    void aLinkWorksOnlyOnce() {
        service.request("ana@example.com");
        var token = lastToken();
        service.reset(token, "a-brand-new-password");

        assertThatThrownBy(() -> service.reset(token, "yet-another-password"))
                .isInstanceOf(InvalidVerificationTokenException.class);
    }

    @Test
    void aNewRequestInvalidatesTheOlderLink() {
        service.request("ana@example.com");
        var first = lastToken();
        service.request("ana@example.com");

        assertThatThrownBy(() -> service.reset(first, "a-brand-new-password"))
                .isInstanceOf(InvalidVerificationTokenException.class);
        service.reset(lastToken(), "a-brand-new-password");
    }

    @Test
    void aLinkExpiresAfterAnHour() {
        service.request("ana@example.com");
        var token = lastToken();
        clock = Clock.offset(clock, Duration.ofMinutes(61));
        var later = new PasswordResetService(
                tokensOf(service), users, hasher, new LoginAttemptLimiter(clock), events::add, clock, refresh);

        assertThatThrownBy(() -> later.reset(token, "a-brand-new-password"))
                .isInstanceOf(InvalidVerificationTokenException.class);
    }

    @Test
    void aWeakPasswordIsRefusedAndTheLinkStaysValid() {
        service.request("ana@example.com");
        var token = lastToken();

        assertThatThrownBy(() -> service.reset(token, "short")).isInstanceOf(RuleViolationException.class);

        service.reset(token, "a-brand-new-password");
    }

    @Test
    void askingTooOftenIsLimitedForAnyAddress() {
        for (int i = 0; i < 5; i++) {
            service.request("nobody@example.com");
        }

        assertThatThrownBy(() -> service.request("nobody@example.com")).isInstanceOf(TooManyAttemptsException.class);
    }

    private static PasswordResetTokens tokensOf(PasswordResetService service) {
        try {
            var field = PasswordResetService.class.getDeclaredField("tokens");
            field.setAccessible(true);
            return (PasswordResetTokens) field.get(service);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
