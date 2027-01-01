package cat.salaq.booking.scheduling.domain;

import java.time.LocalDate;
import java.util.Objects;

/**
 * How often a session repeats. A series ends after {@code count} sessions or on the date
 * {@code until} (inclusive), never both. With neither it is <em>open-ended</em>: it goes on until
 * somebody cancels it, and only the next {@link Occurrences#HORIZON_DAYS} days are on the calendar.
 */
public record Recurrence(Kind kind, Integer count, LocalDate until) {

    public enum Kind {
        ONCE,
        WEEKLY,
        /** The same weekday of the month as the first session ("the second Tuesday"); a fifth one means the last. */
        MONTHLY
    }

    public static final int MAX_OCCURRENCES = 52;

    public Recurrence {
        Objects.requireNonNull(kind, "kind");
        if (kind == Kind.ONCE) {
            count = null;
            until = null;
        } else {
            if (count != null && until != null) {
                throw new RuleViolationException("Give either how many sessions or the last date, not both");
            }
            if (count != null && (count < 1 || count > MAX_OCCURRENCES)) {
                throw new RuleViolationException(
                        "A series has between 1 and %d sessions".formatted(MAX_OCCURRENCES));
            }
        }
    }

    /** Repeats until somebody cancels it. */
    public boolean openEnded() {
        return kind != Kind.ONCE && count == null && until == null;
    }

    public static Recurrence once() {
        return new Recurrence(Kind.ONCE, null, null);
    }
}
