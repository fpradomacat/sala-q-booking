package cat.salaq.booking.booking.infrastructure;

import cat.salaq.booking.booking.domain.BookingPolicy;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionOperations;
import org.springframework.transaction.support.TransactionTemplate;

/** The configurable booking rules (R4, R6) and the transaction helper used for retries. */
@Configuration
@EnableConfigurationProperties(BookingConfiguration.Properties.class)
class BookingConfiguration {

    /**
     * @param cancellationDeadline R4: clients may cancel until this long before the start
     * @param promotionCutoff R6: no automatic promotion from the waiting list this close to the start
     */
    @ConfigurationProperties("salaq.booking")
    record Properties(
            @DefaultValue("24h") Duration cancellationDeadline, @DefaultValue("2h") Duration promotionCutoff) {}

    @Bean
    BookingPolicy bookingPolicy(Properties properties) {
        return new BookingPolicy(properties.cancellationDeadline(), properties.promotionCutoff());
    }

    @Bean
    TransactionOperations transactionOperations(PlatformTransactionManager transactionManager) {
        return new TransactionTemplate(transactionManager);
    }
}
