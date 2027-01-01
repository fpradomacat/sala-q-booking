package cat.salaq.booking.scheduling.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import org.junit.jupiter.api.Test;

class OccurrencesTest {

    private static final ZoneId MADRID = ZoneId.of("Europe/Madrid");

    private static Instant at(String localDateTime) {
        return ZonedDateTime.parse(localDateTime + "[Europe/Madrid]").toInstant();
    }

    private static LocalDate dateOf(Instant instant) {
        return instant.atZone(MADRID).toLocalDate();
    }

    @Test
    void aSingleSessionIsJustItself() {
        var first = at("2027-03-02T19:00:00+01:00");

        assertThat(Occurrences.of(first, Recurrence.once(), MADRID)).containsExactly(first);
    }

    @Test
    void weeklyRepeatsOnTheSameWeekdayForTheGivenCount() {
        var result =
                Occurrences.of(at("2027-03-02T19:00:00+01:00"), new Recurrence(Recurrence.Kind.WEEKLY, 4, null), MADRID);

        assertThat(result).extracting(OccurrencesTest::dateOf)
                .containsExactly(
                        LocalDate.of(2027, 3, 2), LocalDate.of(2027, 3, 9), LocalDate.of(2027, 3, 16), LocalDate.of(2027, 3, 23));
    }

    @Test
    void theLastDateIsInclusive() {
        var result =
                Occurrences.of(
                        at("2027-03-02T19:00:00+01:00"),
                        new Recurrence(Recurrence.Kind.WEEKLY, null, LocalDate.of(2027, 3, 16)),
                        MADRID);

        assertThat(result).hasSize(3);
    }

    @Test
    void aClassStaysAtTheSameLocalTimeWhenTheClocksChange() {
        // Summer time starts on Sunday 28 March 2027: 19:00 stays 19:00 on the wall clock.
        var result =
                Occurrences.of(at("2027-03-23T19:00:00+01:00"), new Recurrence(Recurrence.Kind.WEEKLY, 3, null), MADRID);

        assertThat(result).extracting(i -> i.atZone(MADRID).toLocalTime().toString()).containsOnly("19:00");
        assertThat(result.get(2)).isEqualTo(at("2027-04-06T19:00:00+02:00"));
        assertThat(result.get(1)).isEqualTo(at("2027-03-30T19:00:00+02:00"));
    }

    @Test
    void monthlyKeepsTheNthWeekdayOfTheMonth() {
        // 9 March 2027 is the second Tuesday.
        var result =
                Occurrences.of(at("2027-03-09T18:00:00+01:00"), new Recurrence(Recurrence.Kind.MONTHLY, 4, null), MADRID);

        assertThat(result).extracting(OccurrencesTest::dateOf)
                .containsExactly(
                        LocalDate.of(2027, 3, 9), LocalDate.of(2027, 4, 13), LocalDate.of(2027, 5, 11), LocalDate.of(2027, 6, 8));
    }

    @Test
    void aFifthWeekdayMeansTheLastOneOfEachMonth() {
        // 30 March 2027 is the fifth Tuesday; February has only four.
        var result =
                Occurrences.of(at("2027-03-30T18:00:00+02:00"), new Recurrence(Recurrence.Kind.MONTHLY, 3, null), MADRID);

        assertThat(result).extracting(OccurrencesTest::dateOf)
                .containsExactly(LocalDate.of(2027, 3, 30), LocalDate.of(2027, 4, 27), LocalDate.of(2027, 5, 25));
    }

    @Test
    void aSeriesCannotRunForMoreThanAYear() {
        var first = at("2027-03-02T19:00:00+01:00");

        assertThatThrownBy(
                        () -> Occurrences.of(first, new Recurrence(Recurrence.Kind.WEEKLY, null, LocalDate.of(2028, 4, 1)), MADRID))
                .isInstanceOf(RuleViolationException.class);
        assertThatThrownBy(() -> Occurrences.of(first, new Recurrence(Recurrence.Kind.MONTHLY, 40, null), MADRID))
                .isInstanceOf(RuleViolationException.class);
        assertThat(Occurrences.of(first, new Recurrence(Recurrence.Kind.WEEKLY, 52, null), MADRID)).hasSize(52);
    }

    @Test
    void aRepeatingRuleNeedsExactlyOneEnd() {
        assertThat(new Recurrence(Recurrence.Kind.WEEKLY, null, null).openEnded()).isTrue();
        assertThat(Recurrence.once().openEnded()).isFalse();
        assertThatThrownBy(() -> new Recurrence(Recurrence.Kind.WEEKLY, 3, LocalDate.of(2027, 5, 1)))
                .isInstanceOf(RuleViolationException.class);
        assertThatThrownBy(() -> new Recurrence(Recurrence.Kind.WEEKLY, 0, null)).isInstanceOf(RuleViolationException.class);
        assertThatThrownBy(() -> new Recurrence(Recurrence.Kind.WEEKLY, 53, null)).isInstanceOf(RuleViolationException.class);
    }

    @Test
    void anOpenEndedSeriesFillsTheHorizonOnly() {
        var weekly = Occurrences.of(at("2027-03-02T19:00:00+01:00"), new Recurrence(Recurrence.Kind.WEEKLY, null, null), MADRID);

        assertThat(weekly).hasSize(27).first().isEqualTo(at("2027-03-02T19:00:00+01:00"));
        assertThat(weekly.getLast().atZone(MADRID).toLocalDate()).isBefore(LocalDate.of(2027, 3, 2).plusDays(Occurrences.HORIZON_DAYS + 1));
        assertThat(Occurrences.of(at("2027-03-09T18:00:00+01:00"), new Recurrence(Recurrence.Kind.MONTHLY, null, null), MADRID)).hasSize(6);
    }

    @Test
    void upToKeepsTheWallClockAcrossTheClockChangeWithoutAYearLimit() {
        var all = Occurrences.upTo(at("2027-03-02T19:00:00+01:00"), Recurrence.Kind.WEEKLY, LocalDate.of(2029, 3, 2), MADRID);

        assertThat(all).hasSize(105);
        assertThat(all).allSatisfy(i -> assertThat(i.atZone(MADRID).toLocalTime()).isEqualTo(java.time.LocalTime.of(19, 0)));
    }
}
