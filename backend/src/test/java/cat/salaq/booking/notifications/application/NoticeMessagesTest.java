package cat.salaq.booking.notifications.application;

import static org.assertj.core.api.Assertions.assertThat;

import cat.salaq.booking.booking.BookingNotice.Kind;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class NoticeMessagesTest {

    // 18:30 in Madrid (winter time, UTC+1)
    private static final Instant STARTS = Instant.parse("2027-01-11T17:30:00Z");
    private static final Instant ENDS = STARTS.plusSeconds(3600);
    private static final String LINK = "http://localhost:8081/class/abc";

    private static Email booked(String language, String notes) {
        return NoticeMessages.compose(Kind.BOOKED, "ana@example.com", "Ana", language, "Vinyasa Yoga", STARTS, ENDS, notes, LINK);
    }

    @Test
    void everyMessageCarriesPlainTextAndTheDesignedHtmlInEitherLanguage() {
        for (var language : List.of("ca", "es")) {
            for (var kind : Kind.values()) {
                var email = NoticeMessages.compose(kind, "ana@example.com", "Ana", language, "Vinyasa Yoga", STARTS, ENDS, null, LINK);

                assertThat(email.body()).as(kind + language).startsWith("Hola Ana,").contains("Vinyasa Yoga").contains("18:30 – 19:30 h");
                assertThat(email.html()).as(kind + language).startsWith("<!DOCTYPE html>").contains("Sala Q").contains("Vinyasa Yoga");
            }
        }
    }

    @Test
    void aMessageIsInTheLanguageOfThePersonAndOnlyThatOne() {
        var catalan = booked("ca", null);
        var spanish = booked("es", null);

        assertThat(catalan.subject()).isEqualTo("Reserva confirmada: Vinyasa Yoga");
        assertThat(catalan.body()).contains("La teva reserva està confirmada").contains("dilluns 11 de gener").doesNotContain("Tu reserva");
        assertThat(catalan.html()).contains("lang=\"ca\"").contains("Data i hora").contains("Dilluns 11 de gener · 18:30 – 19:30 h").doesNotContain("Fecha y hora");
        assertThat(spanish.body()).contains("Tu reserva está confirmada").contains("lunes 11 de enero").doesNotContain("La teva");
        assertThat(spanish.html()).contains("lang=\"es\"").contains("Fecha y hora").contains("Lunes 11 de enero · 18:30 – 19:30 h").doesNotContain("Data i hora");
    }

    @Test
    void anUnknownOrMissingLanguageFallsBackToCatalan() {
        assertThat(booked(null, null).body()).contains("La teva reserva");
        assertThat(booked("fr", null).body()).contains("La teva reserva");
    }

    @Test
    void aClientWhoCancelsIsToldTheirBookingWentThrough() {
        var email = NoticeMessages.compose(Kind.CANCELLED_BY_CLIENT, "a@example.com", "Ana", "es", "Yoga", STARTS, ENDS, null, LINK);

        assertThat(email.subject()).isEqualTo("Has cancelado la reserva: Yoga");
        assertThat(email.body()).contains("Has cancelado tu reserva");
    }

    @Test
    void anythingWrittenByAPersonIsEscapedInTheHtml() {
        var email = NoticeMessages.compose(Kind.BOOKED, "a@example.com", "<b>Ana</b>", "ca", "Yoga & <i>co</i>", STARTS, ENDS, "Bring <script>x</script>\nwater", LINK);

        assertThat(email.html()).doesNotContain("<b>Ana</b>").doesNotContain("<script>").doesNotContain("<i>co</i>");
        assertThat(email.html()).contains("&lt;b&gt;Ana&lt;/b&gt;").contains("Yoga &amp; &lt;i&gt;co&lt;/i&gt;").contains("water").contains("<br>");
        assertThat(email.body()).contains("Bring <script>x</script>"); // plain text needs no escaping
    }

    @Test
    void indicationsAppearOnlyWhenTheInstructorWroteSome() {
        var with = booked("es", "Bring a mat");
        var without = booked("es", "  ");

        assertThat(with.html()).contains("Bring a mat").contains("Indicaciones de la sesión");
        assertThat(with.body()).contains("Bring a mat");
        assertThat(without.html()).doesNotContain("Indicaciones");
        assertThat(without.body()).doesNotContain("Indicaciones");
    }

    @Test
    void linkMessagesHaveAButtonAndTheLinkAlsoInThePlainText() {
        var link = "http://localhost:8081/reset-password?token=abc";
        var spanish = NoticeMessages.passwordReset("a@example.com", "Ana", "es", link);
        var catalan = NoticeMessages.passwordReset("a@example.com", "Ana", "ca", link);

        assertThat(spanish.html()).contains("<a href=\"" + link + "\"").contains("Cambiar la contraseña").doesNotContain("Canviar");
        assertThat(catalan.html()).contains("Canviar la contrasenya").doesNotContain("Cambiar");
        assertThat(spanish.body()).contains(link).contains("Hola Ana,");
        assertThat(NoticeMessages.verification("a@example.com", "Ana", "es", link).subject()).isEqualTo("Confirma tu correo");
    }

    @Test
    void aSeriesNamesTheFirstDateAndHowManyMore() {
        var dates = List.of(STARTS, STARTS.plusSeconds(604800), STARTS.plusSeconds(1209600));

        assertThat(NoticeMessages.proposalResolved("a@example.com", "Clara", "ca", "Breathwork", dates, true, null, false, java.time.Duration.ofHours(1)).html()).contains("i 2 sessions més");
        assertThat(NoticeMessages.proposalResolved("a@example.com", "Clara", "es", "Breathwork", dates, true, null, false, java.time.Duration.ofHours(1)).body()).contains("y 2 sesiones más");
    }

    @Test
    void aRejectionGivesTheReason() {
        var email = NoticeMessages.proposalResolved("a@example.com", "Clara", "es", "Yoga", List.of(STARTS), false, "Sala en obres", false, java.time.Duration.ofHours(1));

        assertThat(email.subject()).contains("rechazada");
        assertThat(email.html()).contains("Sala en obres").contains("Motivo");
        assertThat(email.body()).contains("Sala en obres");
    }

    @Test
    void anOpenEndedSeriesSaysSoInsteadOfCountingSessions() {
        var dates = List.of(STARTS, STARTS.plusSeconds(604800), STARTS.plusSeconds(1209600));

        var catalan = NoticeMessages.proposalResolved("a@example.com", "Clara", "ca", "Breathwork", dates, true, null, true, java.time.Duration.ofHours(1));
        var spanish = NoticeMessages.proposalResolved("a@example.com", "Clara", "es", "Breathwork", dates, true, null, true, java.time.Duration.ofHours(1));

        assertThat(catalan.html()).contains("i es repeteix, sense data de fi").doesNotContain("sessions més");
        assertThat(spanish.body()).contains("y se repite, sin fecha de fin").doesNotContain("sesiones más");
    }

    @Test
    void webAddressesInTheIndicationsBecomeLinksInTheHtmlAndStayTextInTheTextPart() {
        var email = booked("es", "Mira https://example.com/ruta?a=1&b=2. Más en http://sala.test/info, gracias");

        assertThat(email.html())
                .contains("<a href=\"https://example.com/ruta?a=1&amp;b=2\"")
                .contains(">https://example.com/ruta?a=1&amp;b=2</a>.")
                .contains("<a href=\"http://sala.test/info\"")
                .contains("</a>, gracias");
        assertThat(email.body()).contains("https://example.com/ruta?a=1&b=2").doesNotContain("<a ");
    }

    @Test
    void onlyHttpAndHttpsAreLinkedAndAnAddressCannotBreakOutOfItsAttribute() {
        var email = booked("ca", "javascript:alert(1) y ftp://x.test y https://x.test/\"onmouseover=\"alert(1)");

        assertThat(email.html()).doesNotContain("href=\"javascript").doesNotContain("href=\"ftp").doesNotContain("\"onmouseover=\"");
        assertThat(email.html()).contains("href=\"https://x.test/&quot;onmouseover=&quot;alert(1\"");
    }

    @Test
    void joiningTheWaitingListIsConfirmedAndSaysWhatHappensNext() {
        var es = NoticeMessages.compose(Kind.WAITLISTED, "a@example.com", "Ana", "es", "Yoga", STARTS, ENDS, "Trae esterilla", LINK);
        var ca = NoticeMessages.compose(Kind.WAITLISTED, "a@example.com", "Ana", "ca", "Yoga", STARTS, ENDS, null, LINK);

        assertThat(es.subject()).isEqualTo("Lista de espera: Yoga");
        assertThat(es.html()).contains("Estás en la lista de espera").doesNotContain("esterilla");
        assertThat(es.body()).contains("Si se libera una plaza").doesNotContain("esterilla");
        assertThat(ca.subject()).isEqualTo("Llista d'espera: Yoga");
    }

    @Test
    void theBookingMessagesLinkToTheClassInTheCalendarAndTheCancellationsDoNot() {
        for (var kind : List.of(Kind.BOOKED, Kind.WAITLISTED, Kind.PROMOTED_FROM_WAITLIST, Kind.ENROLLED_BY_STUDIO)) {
            var email = NoticeMessages.compose(kind, "a@example.com", "Ana", "es", "Yoga", STARTS, ENDS, null, LINK);
            assertThat(email.html()).as(kind.name()).contains("href=\"" + LINK + "\"").contains("Ver la clase en el calendario");
            assertThat(email.body()).as(kind.name()).contains(LINK);
        }
        for (var kind : List.of(Kind.CANCELLED_BY_CLIENT, Kind.REMOVED_BY_STUDIO, Kind.SESSION_CANCELLED)) {
            var email = NoticeMessages.compose(kind, "a@example.com", "Ana", "ca", "Yoga", STARTS, ENDS, null, LINK);
            assertThat(email.html()).as(kind.name()).doesNotContain(LINK);
        }
        assertThat(NoticeMessages.compose(Kind.BOOKED, "a@example.com", "Ana", "ca", "Yoga", STARTS, ENDS, null, LINK).html())
                .contains("Veure la classe al calendari");
    }

    @Test
    void aProposalMessageGivesWhenItStartsAndEnds() {
        var email = NoticeMessages.proposalReceived("a@example.com", "Admin", "es", "Clara", "Yoga", List.of(STARTS), 6, LINK, false, java.time.Duration.ofMinutes(75));

        assertThat(email.html()).contains("Lunes 11 de enero · 18:30 – 19:45 h");
    }
}
