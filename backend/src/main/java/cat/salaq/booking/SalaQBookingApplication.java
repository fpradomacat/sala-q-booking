package cat.salaq.booking;

import java.time.Clock;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class SalaQBookingApplication {

    public static void main(String[] args) {
        SpringApplication.run(SalaQBookingApplication.class, args);
    }

    /** The single source of "now", so time-dependent rules can be tested with a fixed clock. */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
