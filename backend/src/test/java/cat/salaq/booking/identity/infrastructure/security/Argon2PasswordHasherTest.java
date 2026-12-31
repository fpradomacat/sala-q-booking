package cat.salaq.booking.identity.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

class Argon2PasswordHasherTest {

    private final Argon2PasswordHasher hasher = new Argon2PasswordHasher();

    @Test
    void producesAnArgon2idHashThatIsNotThePassword() {
        var hash = hasher.hash("correct horse battery staple");

        assertThat(hash).startsWith("{argon2id}$argon2id$");
        assertThat(hash).doesNotContain("correct horse");
    }

    @Test
    void usesTheOwaspMinimumParameters() {
        assertThat(hasher.hash("whatever-password")).contains("m=19456,t=2,p=1");
    }

    @Test
    void acceptsTheRightPasswordAndRejectsAWrongOne() {
        var hash = hasher.hash("correct horse battery staple");

        assertThat(hasher.matches("correct horse battery staple", hash)).isTrue();
        assertThat(hasher.matches("correct horse battery stapl3", hash)).isFalse();
    }

    @Test
    void hashingTheSamePasswordTwiceGivesDifferentHashes() {
        assertThat(hasher.hash("same-password-twice")).isNotEqualTo(hasher.hash("same-password-twice"));
    }

    @Test
    void stillAcceptsLegacyBcryptHashes() {
        var legacy = "{bcrypt}" + new BCryptPasswordEncoder().encode("an-old-password");

        assertThat(hasher.matches("an-old-password", legacy)).isTrue();
    }
}
