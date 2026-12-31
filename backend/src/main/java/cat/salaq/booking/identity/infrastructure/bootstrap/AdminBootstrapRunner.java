package cat.salaq.booking.identity.infrastructure.bootstrap;

import cat.salaq.booking.identity.application.BootstrapAdminService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Creates the first administrator from {@code ADMIN_EMAIL} and {@code ADMIN_PASSWORD}
 * when no admin exists yet. Does nothing when they are not set.
 */
@Component
class AdminBootstrapRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapRunner.class);

    private final BootstrapAdminService bootstrapAdmin;
    private final String email;
    private final String password;

    AdminBootstrapRunner(
            BootstrapAdminService bootstrapAdmin,
            @Value("${salaq.bootstrap.admin-email:}") String email,
            @Value("${salaq.bootstrap.admin-password:}") String password) {
        this.bootstrapAdmin = bootstrapAdmin;
        this.email = email;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (email.isBlank() || password.isBlank()) {
            return;
        }
        bootstrapAdmin.ensureAdmin(email, password);
        log.info("Administrator account ensured for the configured e-mail");
    }
}
