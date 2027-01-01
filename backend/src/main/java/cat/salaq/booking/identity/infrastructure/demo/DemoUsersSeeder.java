package cat.salaq.booking.identity.infrastructure.demo;

import cat.salaq.booking.identity.application.PasswordHasher;
import cat.salaq.booking.identity.application.UserRepository;
import cat.salaq.booking.identity.domain.Email;
import cat.salaq.booking.identity.domain.Role;
import cat.salaq.booking.identity.domain.User;
import cat.salaq.booking.identity.domain.UserId;
import java.time.Clock;
import java.util.UUID;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates the instructor that the demo sessions refer to. Its password is random
 * and never shown, so the account exists but nobody can sign in with it.
 * Runs before the scheduling demo seeder.
 */
@Component
@Profile("demo")
@Order(1)
class DemoUsersSeeder implements ApplicationRunner {

    /** Same id the scheduling demo seeder uses for its sessions. */
    static final UserId DEMO_INSTRUCTOR = new UserId(UUID.fromString("00000000-0000-0000-0000-00000000b001"));

    private final UserRepository users;
    private final PasswordHasher hasher;
    private final Clock clock;

    DemoUsersSeeder(UserRepository users, PasswordHasher hasher, Clock clock) {
        this.users = users;
        this.hasher = hasher;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.findById(DEMO_INSTRUCTOR).isPresent()) {
            return;
        }
        users.save(
                new User(
                        DEMO_INSTRUCTOR,
                        new Email("instructor@sala-q.local"),
                        "Instructor",
                        "Demo",
                        null,
                        hasher.hash(UUID.randomUUID() + "-" + UUID.randomUUID()),
                        Role.INSTRUCTOR,
                        null,
                        clock.instant(),
                        true));
    }
}
