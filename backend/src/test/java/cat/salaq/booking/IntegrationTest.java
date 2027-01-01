package cat.salaq.booking;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.junit.jupiter.api.Tag;

/**
 * Marks a test that needs the database (Testcontainers) or the whole Spring context: slow and heavy.
 *
 * <p>They do not run with {@code ./mvnw test} or {@code ./mvnw verify}; only with
 * {@code ./mvnw verify -Pintegration}, which is what CI does. Everything else (domain, services,
 * e-mail texts, module boundaries) runs in a few seconds without Docker.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Tag("integration")
public @interface IntegrationTest {}
