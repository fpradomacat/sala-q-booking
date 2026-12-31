package cat.salaq.booking.notifications.infrastructure;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

/** Lets listeners marked {@code @Async} run off the request thread. */
@Configuration
@EnableAsync
class AsyncConfig {}
