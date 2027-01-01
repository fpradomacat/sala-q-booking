package cat.salaq.booking.scheduling.infrastructure;

import cat.salaq.booking.scheduling.application.SeriesExtensionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/** Every night, keeps the open-ended series on the calendar. */
@Configuration
@EnableScheduling
class SeriesExtensionJob {

    private static final Logger log = LoggerFactory.getLogger(SeriesExtensionJob.class);

    private final SeriesExtensionService extension;

    SeriesExtensionJob(SeriesExtensionService extension) {
        this.extension = extension;
    }

    @Scheduled(cron = "0 30 3 * * *", zone = "Europe/Madrid")
    void extend() {
        try {
            int added = extension.extendAll();
            if (added > 0) {
                log.info("Open-ended series: {} sessions added to the calendar", added);
            }
        } catch (RuntimeException failure) {
            log.error("Could not extend the open-ended series", failure);
        }
    }
}
