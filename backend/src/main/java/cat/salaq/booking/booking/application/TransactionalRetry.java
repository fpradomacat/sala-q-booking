package cat.salaq.booking.booking.application;

import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionOperations;

/**
 * Runs a unit of work in its own transaction and repeats the whole thing when another
 * request changed the same session meanwhile. Retrying is correct because each attempt
 * reloads the aggregate and applies the rules again on fresh data.
 */
@Component
public class TransactionalRetry {

    /** Enough for a room's worth of people pressing the button at the same instant. */
    static final int MAX_ATTEMPTS = 25;
    private static final int MAX_PAUSE_MILLIS = 4;

    private final TransactionOperations transactions;

    public TransactionalRetry(TransactionOperations transactions) {
        this.transactions = transactions;
    }

    public <T> T run(Supplier<T> work) {
        for (int attempt = 1; ; attempt++) {
            try {
                return transactions.execute(status -> work.get());
            } catch (ConcurrentBookingUpdateException | OptimisticLockingFailureException conflict) {
                // The version check can fail while saving or only when the transaction commits.
                if (attempt == MAX_ATTEMPTS) {
                    throw conflict instanceof ConcurrentBookingUpdateException known
                            ? known
                            : new ConcurrentBookingUpdateException(conflict);
                }
                pauseBriefly(attempt);
            }
        }
    }

    /** A small random pause, so requests that collided do not collide again in lockstep. */
    private static void pauseBriefly(int attempt) {
        try {
            Thread.sleep(ThreadLocalRandom.current().nextInt(1 + Math.min(attempt, MAX_PAUSE_MILLIS)));
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }
}
