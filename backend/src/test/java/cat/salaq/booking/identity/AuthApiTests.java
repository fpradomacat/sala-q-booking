package cat.salaq.booking.identity;

import cat.salaq.booking.IntegrationTest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import cat.salaq.booking.TestcontainersConfiguration;
import cat.salaq.booking.identity.application.EmailAlreadyRegisteredException;
import cat.salaq.booking.identity.application.RegisterUserCommand;
import cat.salaq.booking.identity.application.RegisterUserService;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Registration, login and access control, end to end over HTTP against a real
 * PostgreSQL. Each test uses its own e-mail, so tests do not interfere.
 */
@IntegrationTest
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AuthApiTests {

    private static final String PASSWORD = "a-long-enough-password";
    /** Same value as config/application.properties in the test resources. */
    private static final String TEST_SECRET = "test-only-secret-not-used-anywhere-else-0123456789";

    @Autowired MockMvc mockMvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired RegisterUserService registerUser;

    private static String uniqueEmail() {
        return "user-" + UUID.randomUUID() + "@example.com";
    }

    private ResultActions register(String email, String password, boolean consent) throws Exception {
        var json =
                """
                {"email":"%s","firstName":"Ana","lastName":"García","phone":"600123123","password":"%s","acceptsPrivacyPolicy":%s}
                """
                        .formatted(email, password, consent);
        return mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions login(String email, String password) throws Exception {
        var json = """
                {"email":"%s","password":"%s"}
                """.formatted(email, password);
        return mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private String loginToken(String email) throws Exception {
        var body = login(email, PASSWORD).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return body.replaceAll(".*\"accessToken\":\"([^\"]+)\".*", "$1");
    }

    private static String forgedToken(String secret, Instant expiresAt) {
        var encoder =
                new NimbusJwtEncoder(
                        new ImmutableSecret<>(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256")));
        var claims =
                JwtClaimsSet.builder()
                        .issuer("sala-q")
                        .subject(UUID.randomUUID().toString())
                        .issuedAt(expiresAt.minusSeconds(7200))
                        .expiresAt(expiresAt)
                        .claim("role", "ADMIN")
                        .build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    // --- registration -------------------------------------------------------------

    @Test
    void registersAClientAndStoresAnArgon2idHash() throws Exception {
        var email = uniqueEmail();

        register(email, PASSWORD, true).andExpect(status().isCreated()).andExpect(jsonPath("$.id").exists());

        var hash = jdbc.queryForObject("select password_hash from app_user where email = ?", String.class, email);
        assertThat(hash).startsWith("{argon2id}$argon2id$").doesNotContain(PASSWORD);
    }

    @Test
    void rejectsADuplicateEmailRegardlessOfCase() throws Exception {
        var email = uniqueEmail();
        register(email, PASSWORD, true).andExpect(status().isCreated());

        register(email.toUpperCase(), PASSWORD, true)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("E-mail already registered"));
    }

    @Test
    void rejectsAWeakPasswordWith422() throws Exception {
        register(uniqueEmail(), "short", true).andExpect(status().isUnprocessableEntity());
    }

    @Test
    void rejectsRegistrationWithoutConsentWith422() throws Exception {
        register(uniqueEmail(), PASSWORD, false).andExpect(status().isUnprocessableEntity());
    }

    @Test
    void rejectsAMalformedBodyWith400() throws Exception {
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void onlyOneOfManySimultaneousRegistrationsOfTheSameEmailSucceeds() throws Exception {
        var email = uniqueEmail();
        int attempts = 8;
        var ready = new CountDownLatch(attempts);
        var go = new CountDownLatch(1);
        var pool = Executors.newFixedThreadPool(attempts);
        try {
            var results = new ArrayList<Future<Boolean>>();
            for (int i = 0; i < attempts; i++) {
                results.add(
                        pool.submit(
                                () -> {
                                    ready.countDown();
                                    go.await();
                                    try {
                                        registerUser.register(
                                                new RegisterUserCommand(email, "Ana", "Test", "600123123", PASSWORD, true));
                                        return true;
                                    } catch (EmailAlreadyRegisteredException duplicate) {
                                        return false;
                                    }
                                }));
            }
            ready.await();
            go.countDown();

            long successes = 0;
            for (var result : results) {
                if (result.get()) {
                    successes++;
                }
            }
            assertThat(successes).isEqualTo(1);
        } finally {
            pool.shutdownNow();
        }
    }

    // --- login and profile --------------------------------------------------------

    @Test
    void loginReturnsABearerTokenThatOpensTheProfile() throws Exception {
        var email = uniqueEmail();
        register(email, PASSWORD, true).andExpect(status().isCreated());

        login(email, PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresInSeconds").value(org.hamcrest.Matchers.greaterThan(1700)));

        mockMvc.perform(get("/api/me").header("Authorization", "Bearer " + loginToken(email)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.role").value("CLIENT"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void wrongPasswordAndUnknownEmailGetTheSameAnswer() throws Exception {
        var email = uniqueEmail();
        register(email, PASSWORD, true).andExpect(status().isCreated());

        var wrongPassword = login(email, "this-is-not-the-password").andExpect(status().isUnauthorized()).andReturn();
        var unknownEmail = login(uniqueEmail(), PASSWORD).andExpect(status().isUnauthorized()).andReturn();

        assertThat(wrongPassword.getResponse().getContentAsString())
                .isEqualTo(unknownEmail.getResponse().getContentAsString());
    }

    // --- access control -----------------------------------------------------------

    @Test
    void theProfileNeedsAToken() throws Exception {
        mockMvc.perform(get("/api/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void garbageTokensAreRejected() throws Exception {
        mockMvc.perform(get("/api/me").header("Authorization", "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tokensSignedWithAnotherKeyAreRejected() throws Exception {
        var forged = forgedToken("another-secret-that-is-long-enough-to-sign", Instant.now().plusSeconds(600));

        mockMvc.perform(get("/api/me").header("Authorization", "Bearer " + forged))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void expiredTokensAreRejected() throws Exception {
        var expired = forgedToken(TEST_SECRET, Instant.now().minusSeconds(3600));

        mockMvc.perform(get("/api/me").header("Authorization", "Bearer " + expired))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void theCalendarStaysPublic() throws Exception {
        mockMvc.perform(get("/api/sessions")
                        .param("from", "2027-01-10T23:00:00Z")
                        .param("to", "2027-01-17T23:00:00Z"))
                .andExpect(status().isOk());
    }

    @Test
    void healthIsPublicButOtherActuatorEndpointsAreNot() throws Exception {
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
        mockMvc.perform(get("/actuator/env")).andExpect(status().isUnauthorized());
    }

    @Test
    void fiveWrongPasswordsAnswer429WithRetryAfterAndThenEvenTheRightOneIsRefused() throws Exception {
        var email = uniqueEmail();
        register(email, PASSWORD, true).andExpect(status().isCreated());

        for (int i = 0; i < 5; i++) {
            login(email, "not-the-password-at-all").andExpect(status().isUnauthorized());
        }

        login(email, PASSWORD)
                .andExpect(status().isTooManyRequests())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header().exists("Retry-After"));
        // Another person is not affected.
        var other = uniqueEmail();
        register(other, PASSWORD, true).andExpect(status().isCreated());
        login(other, PASSWORD).andExpect(status().isOk());
    }

    @Test
    void resendingNeedsASignedInUserAndVerifyIsPublic() throws Exception {
        mockMvc.perform(post("/api/auth/resend-verification")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/auth/verify-email").contentType(MediaType.APPLICATION_JSON).content("{\"token\":\"nope\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void aSignedInPersonChangesTheirPasswordAndUsesTheNewOne() throws Exception {
        var email = uniqueEmail();
        register(email, PASSWORD, true).andExpect(status().isCreated());
        var token = loginToken(email);
        var newPassword = "a-brand-new-password";
        java.util.function.Function<String, String> body =
                current -> "{\"currentPassword\":\"%s\",\"newPassword\":\"%s\"}".formatted(current, newPassword);

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/me/password")
                        .contentType(MediaType.APPLICATION_JSON).content(body.apply(PASSWORD)))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/me/password")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(body.apply("not-my-password")))
                .andExpect(status().isUnprocessableEntity());
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/me/password")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(body.apply(PASSWORD)))
                .andExpect(status().isNoContent());

        login(email, PASSWORD).andExpect(status().isUnauthorized());
        login(email, newPassword).andExpect(status().isOk());
    }

    @Test
    void forgottenPasswordIsResetWithTheEmailedLinkOnce() throws Exception {
        var email = uniqueEmail();
        register(email, PASSWORD, true).andExpect(status().isCreated());
        var userId = jdbc.queryForObject("select id from app_user where email = ?", java.util.UUID.class, email);
        var token = "known-reset-token-" + java.util.UUID.randomUUID();
        jdbc.update(
                "insert into password_reset_token (token_hash, user_id, created_at, expires_at) values (?, ?, now(), now() + interval '1 hour')",
                sha256Hex(token), userId);
        var body = "{\"token\":\"%s\",\"newPassword\":\"a-brand-new-password\"}".formatted(token);

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isNoContent());

        login(email, PASSWORD).andExpect(status().isUnauthorized());
        login(email, "a-brand-new-password").andExpect(status().isOk());
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
    }

    @Test
    void askingForAResetAnswersTheSameForKnownAndUnknownAddresses() throws Exception {
        var email = uniqueEmail();
        register(email, PASSWORD, true).andExpect(status().isCreated());

        for (var address : new String[] {email, uniqueEmail()}) {
            mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/auth/forgot-password")
                            .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"%s\"}".formatted(address)))
                    .andExpect(status().isNoContent());
        }
    }

    private static String sha256Hex(String value) throws Exception {
        return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                .digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }

    @Test
    void registrationWithoutAPhoneIsRejected() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"firstName\":\"Ana\",\"lastName\":\"García\",\"phone\":\"  \",\"password\":\"%s\",\"acceptsPrivacyPolicy\":true}"
                                .formatted(uniqueEmail(), PASSWORD)))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void aSignedInPersonEditsTheirNameAndPhoneButNotTheEmail() throws Exception {
        var email = uniqueEmail();
        register(email, PASSWORD, true).andExpect(status().isCreated());
        var token = loginToken(email);
        var put = org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/me")
                .contentType(MediaType.APPLICATION_JSON);

        mockMvc.perform(put.content("{\"firstName\":\"A\",\"lastName\":\"B\",\"phone\":\"1\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/me")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Anna\",\"lastName\":\"Pérez Soler\",\"phone\":\"  \"}"))
                .andExpect(status().is4xxClientError());
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/me")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Anna\",\"lastName\":\"Pérez Soler\",\"phone\":\"611222333\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.displayName").value("Anna Pérez Soler"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.phone").value("611222333"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.email").value(email));
    }

    // --- language ------------------------------------------------------------------

    private String registerWithLanguage(String email, String language) throws Exception {
        var json = """
                {"email":"%s","firstName":"Ana","lastName":"García","phone":"600123123","password":"%s","acceptsPrivacyPolicy":true,"language":%s}
                """.formatted(email, PASSWORD, language);
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated());
        return loginToken(email);
    }

    private ResultActions me(String token) throws Exception {
        return mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/me")
                .header("Authorization", "Bearer " + token));
    }

    @Test
    void theLanguageIsCatalanByDefaultAndRegistrationCanSetIt() throws Exception {
        var plain = uniqueEmail();
        register(plain, PASSWORD, true).andExpect(status().isCreated());
        var spanish = registerWithLanguage(uniqueEmail(), "\"es\"");

        me(loginToken(plain)).andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.language").value("ca"));
        me(spanish).andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.language").value("es"));
    }

    @Test
    void aSignedInPersonChangesTheirLanguageAndItSticks() throws Exception {
        var token = registerWithLanguage(uniqueEmail(), "null");
        var put = org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/me/language")
                .contentType(MediaType.APPLICATION_JSON);

        mockMvc.perform(put.content("{\"language\":\"es\"}")).andExpect(status().isUnauthorized());
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/me/language")
                        .header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"language\":\"es\"}"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.language").value("es"));

        me(token).andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.language").value("es"));
    }

    @Test
    void onlyCatalanAndSpanishAreAccepted() throws Exception {
        var token = registerWithLanguage(uniqueEmail(), "null");

        for (var bad : new String[] {"fr", "", "ES", "ca;drop"}) {
            mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/me/language")
                            .header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"language\":\"" + bad + "\"}"))
                    .andExpect(status().isBadRequest());
        }
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + uniqueEmail() + "\",\"firstName\":\"A\",\"lastName\":\"B\",\"phone\":\"6\",\"password\":\"" + PASSWORD + "\",\"acceptsPrivacyPolicy\":true,\"language\":\"fr\"}"))
                .andExpect(status().isBadRequest());
    }

    // --- staying signed in (refresh token in a cookie) ------------------------------

    private static final String COOKIE = "sala_q_refresh";

    private static String cookieValue(ResultActions result) throws Exception {
        var header = result.andReturn().getResponse().getHeader("Set-Cookie");
        assertThat(header).isNotNull().startsWith(COOKIE + "=");
        return header.substring((COOKIE + "=").length(), header.indexOf(';'));
    }

    private ResultActions refresh(String cookie) throws Exception {
        var request = post("/api/auth/refresh");
        return mockMvc.perform(cookie == null ? request : request.cookie(new jakarta.servlet.http.Cookie(COOKIE, cookie)));
    }

    private String signedInCookie() throws Exception {
        var email = uniqueEmail();
        register(email, PASSWORD, true).andExpect(status().isCreated());
        return cookieValue(login(email, PASSWORD).andExpect(status().isOk()));
    }

    @Test
    void loggingInSetsAnHttpOnlyStrictCookieScopedToTheAuthRoutes() throws Exception {
        var email = uniqueEmail();
        register(email, PASSWORD, true).andExpect(status().isCreated());

        var header = login(email, PASSWORD).andExpect(status().isOk()).andReturn().getResponse().getHeader("Set-Cookie");

        assertThat(header).contains("HttpOnly").contains("SameSite=Strict").contains("Path=/api/auth").contains("Max-Age=2592000");
    }

    @Test
    void theCookieGivesANewAccessTokenAndRotates() throws Exception {
        var first = signedInCookie();

        var result = refresh(first).andExpect(status().isOk()).andExpect(jsonPath("$.accessToken").isNotEmpty());
        var second = cookieValue(result);

        assertThat(second).isNotEqualTo(first);
        var token = result.andReturn().getResponse().getContentAsString().replaceAll(".*\"accessToken\":\"([^\"]+)\".*", "$1");
        mockMvc.perform(get("/api/me").header("Authorization", "Bearer " + token)).andExpect(status().isOk());
    }

    @Test
    void aCookieUsedTwiceIsRefusedAndEndsTheSession() throws Exception {
        var first = signedInCookie();
        var second = cookieValue(refresh(first).andExpect(status().isOk()));
        Thread.sleep(10_500); // past the grace period for simultaneous requests

        var reuse = refresh(first).andExpect(status().isUnauthorized()).andReturn().getResponse().getHeader("Set-Cookie");

        assertThat(reuse).contains("Max-Age=0");
        refresh(second).andExpect(status().isUnauthorized());
    }

    @Test
    void withoutACookieOrWithAnInventedOneThereIsNoSession() throws Exception {
        refresh(null).andExpect(status().isUnauthorized());
        refresh("made-up").andExpect(status().isUnauthorized());
    }

    @Test
    void loggingOutEndsTheCookieAndClearsIt() throws Exception {
        var cookie = signedInCookie();

        var header = mockMvc.perform(post("/api/auth/logout").cookie(new jakarta.servlet.http.Cookie(COOKIE, cookie)))
                .andExpect(status().isNoContent()).andReturn().getResponse().getHeader("Set-Cookie");

        assertThat(header).contains("Max-Age=0");
        refresh(cookie).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/auth/logout")).andExpect(status().isNoContent());
    }

    @Test
    void twoSimultaneousRefreshesOfTheSameCookieNeverBothSucceed() throws Exception {
        var cookie = signedInCookie();
        var start = new CountDownLatch(1);
        var pool = Executors.newFixedThreadPool(4);
        var results = new ArrayList<Future<Integer>>();
        for (int i = 0; i < 4; i++) {
            results.add(pool.submit(() -> {
                start.await();
                return refresh(cookie).andReturn().getResponse().getStatus();
            }));
        }
        start.countDown();
        int ok = 0;
        for (var result : results) {
            if (result.get() == 200) {
                ok++;
            }
        }
        pool.shutdown();

        assertThat(ok).isEqualTo(1);
    }
}
