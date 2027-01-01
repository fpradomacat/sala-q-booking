package cat.salaq.booking;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Start times for integration tests that share one room and database: every call returns a slot
 * two hours after the previous one, so no two tests ever ask for the same room at the same time.
 */
final class TestSlots {

    private static final AtomicInteger NEXT = new AtomicInteger();

    private TestSlots() {}

    /** Roughly {@code days} from now, on the hour, and free of every slot handed out before. */
    static Instant inDays(int days) {
        return Instant.now().truncatedTo(ChronoUnit.HOURS).plus(Duration.ofDays(days)).plus(Duration.ofHours(2L * NEXT.incrementAndGet()));
    }
}
