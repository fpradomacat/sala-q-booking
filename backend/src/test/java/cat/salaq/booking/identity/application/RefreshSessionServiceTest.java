package cat.salaq.booking.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RefreshSessionServiceTest {

    private static final Instant START = Instant.parse("2027-01-10T10:00:00Z");

    private final IdentityFakes.Users users = new IdentityFakes.Users();
    private final IdentityFakes.RefreshStore store = new IdentityFakes.RefreshStore();
    private Clock clock = Clock.fixed(START, ZoneOffset.UTC);
    private cat.salaq.booking.identity.domain.UserId ana;
    private cat.salaq.booking.identity.domain.UserId bea;

    @BeforeEach
    void setUp() {
        var hasher = new IdentityFakes.Hasher();
        ana = register("ana@example.com", hasher);
        bea = register("bea@example.com", hasher);
    }

    private cat.salaq.booking.identity.domain.UserId register(String email, IdentityFakes.Hasher hasher) {
        return new RegisterUserService(users, hasher, clock, IdentityFakes.verification(users, clock))
                .register(new RegisterUserCommand(email, "Ana", "Test", "600123123", "a-long-enough-pw", true));
    }

    private RefreshSessionService service() {
        return new RefreshSessionService(store, users, new IdentityFakes.Tokens(), clock, Duration.ofDays(30));
    }

    private void later(Duration time) {
        clock = Clock.fixed(clock.instant().plus(time), ZoneOffset.UTC);
    }

    @Test
    void aRefreshTokenGivesANewAccessTokenAndANewRefreshToken() {
        var first = service().start(ana);

        var refreshed = service().refresh(first);

        assertThat(refreshed.access().userId()).isEqualTo(ana);
        assertThat(refreshed.refreshToken()).isNotBlank().isNotEqualTo(first);
    }

    @Test
    void onlyTheHashIsStored() {
        var secret = service().start(ana);

        assertThat(store.stored.keySet()).doesNotContain(secret).allMatch(key -> key.length() == 64);
    }

    @Test
    void theNewTokenKeepsTheSessionGoingAndTheOldOneStopsWorking() {
        var first = service().start(ana);
        var second = service().refresh(first).refreshToken();
        later(Duration.ofMinutes(5));

        assertThatThrownBy(() -> service().refresh(first)).isInstanceOf(InvalidRefreshTokenException.class);
        // The reuse ended every session, including the newest token
        assertThatThrownBy(() -> service().refresh(second)).isInstanceOf(InvalidRefreshTokenException.class);
    }

    @Test
    void aDoubleRequestRightAfterARefreshIsRefusedButDoesNotEndTheSession() {
        var first = service().start(ana);
        var second = service().refresh(first).refreshToken();
        later(Duration.ofSeconds(3));

        assertThatThrownBy(() -> service().refresh(first)).isInstanceOf(InvalidRefreshTokenException.class);

        assertThat(service().refresh(second).access().userId()).isEqualTo(ana);
    }

    @Test
    void reuseEndsTheSessionsOfThatPersonOnly() {
        var anaToken = service().start(ana);
        var beaToken = service().start(bea);
        service().refresh(anaToken);
        later(Duration.ofMinutes(1));

        assertThatThrownBy(() -> service().refresh(anaToken)).isInstanceOf(InvalidRefreshTokenException.class);

        assertThat(service().refresh(beaToken).access().userId()).isEqualTo(bea);
    }

    @Test
    void anExpiredTokenIsRefused() {
        var token = service().start(ana);
        later(Duration.ofDays(31));

        assertThatThrownBy(() -> service().refresh(token)).isInstanceOf(InvalidRefreshTokenException.class);
    }

    @Test
    void usingTheAppKeepsExtendingTheSession() {
        var token = service().start(ana);
        for (int week = 0; week < 6; week++) {
            later(Duration.ofDays(20));
            token = service().refresh(token).refreshToken();
        }

        assertThat(service().refresh(token).access().userId()).isEqualTo(ana);
    }

    @Test
    void unknownBlankOrMissingTokensAreRefused() {
        assertThatThrownBy(() -> service().refresh("nope")).isInstanceOf(InvalidRefreshTokenException.class);
        assertThatThrownBy(() -> service().refresh(" ")).isInstanceOf(InvalidRefreshTokenException.class);
        assertThatThrownBy(() -> service().refresh(null)).isInstanceOf(InvalidRefreshTokenException.class);
    }

    @Test
    void signingOutEndsThatTokenAndEndAllEndsEveryone() {
        var one = service().start(ana);
        var two = service().start(ana);

        service().end(one);
        assertThatThrownBy(() -> service().refresh(one)).isInstanceOf(InvalidRefreshTokenException.class);

        service().endAll(ana);
        assertThatThrownBy(() -> service().refresh(two)).isInstanceOf(InvalidRefreshTokenException.class);
        service().end(null); // signing out without a cookie is fine
    }
}
