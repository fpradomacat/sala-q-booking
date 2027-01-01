package cat.salaq.booking.scheduling.domain;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;

/**
 * The start instants of every session of a recurrence. Dates are worked out on the wall clock of
 * the venue, so a 19:00 class stays at 19:00 when the clocks change.
 */
public final class Occurrences {

    /** A series may not stretch over more than this many days. */
    static final int MAX_SPAN_DAYS = 366;

    private Occurrences() {}

    /** How far ahead an open-ended series is kept on the calendar. */
    public static final int HORIZON_DAYS = 183;

    public static List<Instant> of(Instant first, Recurrence recurrence, ZoneId zone) {
        var firstDate = first.atZone(zone).toLocalDate();
        if (recurrence.kind() == Recurrence.Kind.ONCE) {
            return List.of(first);
        }
        if (recurrence.openEnded()) {
            return upTo(first, recurrence.kind(), firstDate.plusDays(HORIZON_DAYS), zone);
        }
        var last = firstDate.plusDays(MAX_SPAN_DAYS);
        if (recurrence.until() != null && recurrence.until().isAfter(last)) {
            throw new RuleViolationException("A series cannot run for more than a year");
        }
        var time = first.atZone(zone).toLocalTime();
        var result = new ArrayList<Instant>();
        result.add(first);
        for (int step = 1; ; step++) {
            var date = next(firstDate, recurrence.kind(), step);
            if (recurrence.count() != null ? result.size() >= recurrence.count() : date.isAfter(recurrence.until())) {
                break;
            }
            if (date.isAfter(last)) {
                throw new RuleViolationException("A series cannot run for more than a year");
            }
            result.add(ZonedDateTime.of(date, time, zone).toInstant());
        }
        return List.copyOf(result);
    }

    /** Every occurrence from {@code first} up to and including {@code lastDate}, with no other limit. */
    public static List<Instant> upTo(Instant first, Recurrence.Kind kind, LocalDate lastDate, ZoneId zone) {
        var start = first.atZone(zone);
        var result = new ArrayList<Instant>();
        result.add(first);
        for (int step = 1; kind != Recurrence.Kind.ONCE; step++) {
            var date = next(start.toLocalDate(), kind, step);
            if (date.isAfter(lastDate)) {
                break;
            }
            result.add(ZonedDateTime.of(date, start.toLocalTime(), zone).toInstant());
        }
        return List.copyOf(result);
    }

    private static LocalDate next(LocalDate firstDate, Recurrence.Kind kind, int step) {
        if (kind == Recurrence.Kind.WEEKLY) {
            return firstDate.plusWeeks(step);
        }
        DayOfWeek weekday = firstDate.getDayOfWeek();
        int nth = (firstDate.getDayOfMonth() - 1) / 7 + 1;
        var month = YearMonth.from(firstDate).plusMonths(step).atDay(1);
        return nth == 5
                ? month.with(TemporalAdjusters.lastInMonth(weekday))
                : month.with(TemporalAdjusters.dayOfWeekInMonth(nth, weekday));
    }
}
