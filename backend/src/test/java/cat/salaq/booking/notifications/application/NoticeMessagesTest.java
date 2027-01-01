package cat.salaq.booking.notifications.application;

import static org.assertj.core.api.Assertions.assertThat;

import cat.salaq.booking.booking.BookingNotice.Kind;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class NoticeMessagesTest {

    // 18:30 in Madrid (winter time, UTC+1)
    private static final Instant STARTS = Instant.parse("2027-01-11T17:30:00Z");

    @Test
    void everyMessageCarriesPlainTextAndTheDesignedHtml() {
        for (var kind : Kind.values()) {
            var email = NoticeMessages.compose(kind, "ana@example.com", "Ana", "Vinyasa Yoga", STARTS, null);

            assertThat(email.body()).as(kind.name()).startsWith("Hola Ana,").contains("Vinyasa Yoga").contains("18:30");
            assertThat(email.html()).as(kind.name()).startsWith("<!DOCTYPE html>").contains("Sala Q").contains("Vinyasa Yoga");
        }
    }

    @Test
    void theDateAndTimeAreSetApartInBothLanguages() {
        var html = NoticeMessages.compose(Kind.BOOKED, "a@example.com", "Ana", "Yoga", STARTS, null).html();

        assertThat(html).contains("Dilluns 11 de gener · 18:30").contains("Lunes 11 de enero · 18:30");
    }

    @Test
    void aClientWhoCancelsIsToldTheirBookingWentThrough() {
        var email = NoticeMessages.compose(Kind.CANCELLED_BY_CLIENT, "a@example.com", "Ana", "Yoga", STARTS, null);

        assertThat(email.subject()).contains("Has cancel·lat la reserva").contains("Has cancelado la reserva");
        assertThat(email.body()).contains("Has cancel·lat la teva reserva").contains("Has cancelado tu reserva");
    }

    @Test
    void anythingWrittenByAPersonIsEscapedInTheHtml() {
        var email = NoticeMessages.compose(Kind.BOOKED, "a@example.com", "<b>Ana</b>", "Yoga & <i>co</i>", STARTS, "Bring <script>x</script>\nwater");

        assertThat(email.html()).doesNotContain("<b>Ana</b>").doesNotContain("<script>").doesNotContain("<i>co</i>");
        assertThat(email.html()).contains("&lt;b&gt;Ana&lt;/b&gt;").contains("Yoga &amp; &lt;i&gt;co&lt;/i&gt;").contains("water").contains("<br>");
        assertThat(email.body()).contains("Bring <script>x</script>"); // plain text needs no escaping
    }

    @Test
    void indicationsAppearOnlyWhenTheInstructorWroteSome() {
        var with = NoticeMessages.compose(Kind.BOOKED, "a@example.com", "Ana", "Yoga", STARTS, "Bring a mat");
        var without = NoticeMessages.compose(Kind.BOOKED, "a@example.com", "Ana", "Yoga", STARTS, "  ");

        assertThat(with.html()).contains("Bring a mat").contains("Indicacions de la sessió");
        assertThat(with.body()).contains("Bring a mat");
        assertThat(without.html()).doesNotContain("Indicacions");
        assertThat(without.body()).doesNotContain("Indicacions");
    }

    @Test
    void linkMessagesHaveAButtonAndTheLinkAlsoInThePlainText() {
        var link = "http://localhost:8081/reset-password?token=abc";
        var email = NoticeMessages.passwordReset("a@example.com", "Ana", link);

        assertThat(email.html()).contains("<a href=\"" + link + "\"").contains("Canviar la contrasenya").contains("Cambiar la contraseña");
        assertThat(email.body()).contains(link).contains("Hola Ana,");
    }

    @Test
    void aSeriesNamesTheFirstDateAndHowManyMore() {
        var email = NoticeMessages.proposalResolved(
                "a@example.com", "Clara", "Breathwork", List.of(STARTS, STARTS.plusSeconds(604800), STARTS.plusSeconds(1209600)), true, null);

        assertThat(email.html()).contains("i 2 sessions més").contains("y 2 sesiones más");
        assertThat(email.body()).contains("i 2 sessions més");
    }

    @Test
    void aRejectionGivesTheReason() {
        var email = NoticeMessages.proposalResolved("a@example.com", "Clara", "Yoga", List.of(STARTS), false, "Sala en obres");

        assertThat(email.subject()).contains("rebutjada");
        assertThat(email.html()).contains("Sala en obres").contains("Motiu");
        assertThat(email.body()).contains("Sala en obres");
    }
}
