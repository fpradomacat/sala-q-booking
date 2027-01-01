package cat.salaq.booking.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cat.salaq.booking.identity.domain.Role;
import cat.salaq.booking.identity.domain.RuleViolationException;
import cat.salaq.booking.identity.domain.UserId;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RoleManagementServicesTest {

    private static final Instant NOW = Instant.parse("2027-01-10T10:00:00Z");
    private static final String PASSWORD = "a-long-enough-password";

    private final IdentityFakes.Users users = new IdentityFakes.Users();
    private final ChangeUserRoleService changeRole = new ChangeUserRoleService(users);
    private final UserDirectoryService directory = new UserDirectoryService(users, new IdentityFakes.Photos());

    private UserId admin;
    private UserId ana;

    @BeforeEach
    void setUp() {
        var hasher = new IdentityFakes.Hasher();
        var clock = Clock.fixed(NOW, ZoneOffset.UTC);
        new BootstrapAdminService(users, hasher, clock).ensureAdmin("admin@example.com", PASSWORD);
        admin = users.stored.values().iterator().next().id();
        ana = new RegisterUserService(users, hasher, clock, IdentityFakes.verification(users, clock))
                .register(new RegisterUserCommand("ana@example.com", "Ana", "Test", "600123123", PASSWORD, true));
    }

    @Test
    void anAdminCanPromoteSomeoneElse() {
        changeRole.changeRole(admin, ana, Role.INSTRUCTOR);

        assertThat(users.stored.get(ana).role()).isEqualTo(Role.INSTRUCTOR);
    }

    @Test
    void anAdminCannotChangeTheirOwnRole() {
        assertThatThrownBy(() -> changeRole.changeRole(admin, admin, Role.CLIENT))
                .isInstanceOf(RuleViolationException.class);
        assertThat(users.stored.get(admin).role()).isEqualTo(Role.ADMIN);
    }

    @Test
    void changingTheRoleOfAnUnknownUserFails() {
        assertThatThrownBy(() -> changeRole.changeRole(admin, new UserId(UUID.randomUUID()), Role.INSTRUCTOR))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void onlyInstructorsAndAdminsCanLeadSessions() {
        assertThat(directory.canLeadSessions(ana.value())).isFalse();

        changeRole.changeRole(admin, ana, Role.INSTRUCTOR);

        assertThat(directory.canLeadSessions(ana.value())).isTrue();
        assertThat(directory.canLeadSessions(admin.value())).isTrue();
        assertThat(directory.canLeadSessions(UUID.randomUUID())).isFalse();
    }

    @Test
    void listsUsersOptionallyFilteredByRole() {
        var list = new ListUsersService(users);

        assertThat(list.list(null, "", 50)).extracting(UserProfile::email).containsExactly("admin@example.com", "ana@example.com");
        assertThat(list.list(Role.ADMIN, "", 50)).extracting(UserProfile::email).containsExactly("admin@example.com");
        assertThat(list.list(Role.INSTRUCTOR, "", 50)).isEmpty();
    }

    @Test
    void searchesByPartOfTheNameOrTheEmailIgnoringCaseAndCapsTheResult() {
        var list = new ListUsersService(users);

        assertThat(list.list(null, "ANA@", 50)).extracting(UserProfile::email).containsExactly("ana@example.com");
        assertThat(list.list(null, "example", 1)).hasSize(1);
        assertThat(list.list(null, "nobody", 50)).isEmpty();
    }
}
