package cat.salaq.booking.scheduling.infrastructure.demo;

import cat.salaq.booking.IntegrationTest;
import static org.assertj.core.api.Assertions.assertThat;

import cat.salaq.booking.TestcontainersConfiguration;
import cat.salaq.booking.scheduling.application.ListSessionsService;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

@IntegrationTest
@SpringBootTest
@ActiveProfiles("demo")
@Import(TestcontainersConfiguration.class)
class DemoDataSeederTests {

    @Autowired DemoDataSeeder seeder;
    @Autowired ListSessionsService listSessions;

    @Test
    void seedsUpcomingSessionsAndIsSafeToRunAgain() {
        var from = Instant.now();
        var to = from.plus(Duration.ofDays(28));

        var firstRun = listSessions.list(from, to);
        seeder.run(new DefaultApplicationArguments());
        var secondRun = listSessions.list(from, to);

        assertThat(firstRun).isNotEmpty();
        assertThat(firstRun).extracting(s -> s.activityName()).contains("Ioga Vinyasa", "Breathwork");
        assertThat(secondRun).hasSameSizeAs(firstRun);
    }
}
