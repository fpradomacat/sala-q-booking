package cat.salaq.booking.notifications.application;

import static org.assertj.core.api.Assertions.assertThat;

import cat.salaq.booking.booking.BookingNotice;
import cat.salaq.booking.booking.BookingNotice.Kind;
import cat.salaq.booking.identity.UserDirectory;
import cat.salaq.booking.identity.UserSummary;
import cat.salaq.booking.scheduling.SessionLookup;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class BookingNoticeListenerTest {

    private static final UUID SESSION = UUID.randomUUID();
    private static final UUID ANA = UUID.randomUUID();
    // 17:30 UTC in January is 18:30 in the room.
    private static final Instant STARTS = Instant.parse("2027-01-15T17:30:00Z");

    private final List<Email> sent = new ArrayList<>();
    private final UserDirectory users =
            new UserDirectory() {
                @Override
                public boolean isEmailVerified(UUID userId) {
                    return true;
                }

                @Override
                public boolean canLeadSessions(UUID userId) {
                    return false;
                }

                @Override
                public List<UserSummary> summaries(Collection<UUID> ids) {
                    return ids.contains(ANA) ? List.of(new UserSummary(ANA, "Ana Garcia", "ana@example.com")) : List.of();
                }
            };
    private final SessionLookup sessions =
            id -> id.equals(SESSION) ? Optional.of(new SessionLookup.SessionInfo("Vinyasa Yoga", STARTS, null, STARTS.plusSeconds(3600))) : Optional.empty();
    private final BookingNoticeListener listener = new BookingNoticeListener(users, sessions, sent::add, "http://localhost:8081");

    @Test
    void tellsAPromotedPersonTheirSpotIsConfirmedInTheirLanguageAtRoomTime() {
        listener.handle(new BookingNotice(Kind.PROMOTED_FROM_WAITLIST, SESSION, ANA));

        assertThat(sent).hasSize(1);
        var email = sent.get(0);
        assertThat(email.to()).isEqualTo("ana@example.com");
        assertThat(email.subject()).contains("Plaça confirmada").contains("Vinyasa Yoga");
        assertThat(email.body()).contains("Hola Ana,").doesNotContain("Garcia").contains("18:30").contains("ja tens la reserva confirmada").doesNotContain("ya tienes");
    }

    @Test
    void everyKindOfNoticeProducesAMessageThatNamesTheSession() {
        for (var kind : Kind.values()) {
            sent.clear();

            listener.handle(new BookingNotice(kind, SESSION, ANA));

            assertThat(sent).as(kind.name()).hasSize(1);
            assertThat(sent.get(0).body()).as(kind.name()).contains("Vinyasa Yoga");
        }
    }

    @Test
    void aBookingConfirmationCarriesTheInstructorsIndicationsWhenThereAreAny() {
        var withNotes =
                new BookingNoticeListener(
                        users,
                        id -> Optional.of(new SessionLookup.SessionInfo("Breathwork", STARTS, "Fill in the health form before you come.")),
                        sent::add, "http://localhost:8081");

        withNotes.handle(new BookingNotice(Kind.BOOKED, SESSION, ANA));
        listener.handle(new BookingNotice(Kind.BOOKED, SESSION, ANA));

        assertThat(sent).hasSize(2);
        assertThat(sent.get(0).body()).contains("Breathwork").contains("Fill in the health form before you come.");
        assertThat(sent.get(1).body()).doesNotContain("Indicacions");
    }

    @Test
    void sendsNothingWhenThePersonOrTheSessionNoLongerExists() {
        listener.handle(new BookingNotice(Kind.SESSION_CANCELLED, SESSION, UUID.randomUUID()));
        listener.handle(new BookingNotice(Kind.SESSION_CANCELLED, UUID.randomUUID(), ANA));

        assertThat(sent).isEmpty();
    }

    @Test
    void aBrokenMailServerNeverEscapesTheListener() {
        var failing = new BookingNoticeListener(users, sessions, email -> { throw new IllegalStateException("smtp down"); }, "http://localhost:8081");

        failing.on(new BookingNotice(Kind.ENROLLED_BY_STUDIO, SESSION, ANA)); // must not throw
    }

    @Test
    void writesToEachPersonInTheirOwnLanguage() {
        var spanishSpeaker =
                new cat.salaq.booking.identity.UserDirectory() {
                    @Override
                    public boolean isEmailVerified(UUID userId) {
                        return true;
                    }

                    @Override
                    public boolean canLeadSessions(UUID userId) {
                        return false;
                    }

                    @Override
                    public List<UserSummary> summaries(Collection<UUID> ids) {
                        return List.of(new UserSummary(ANA, "Ana Garcia", "ana@example.com", null, "Ana", "es"));
                    }
                };
        var spanishListener = new BookingNoticeListener(spanishSpeaker, sessions, sent::add, "http://localhost:8081");

        spanishListener.handle(new BookingNotice(Kind.BOOKED, SESSION, ANA));

        assertThat(sent.get(0).subject()).isEqualTo("Reserva confirmada: Vinyasa Yoga");
        assertThat(sent.get(0).body()).contains("Tu reserva está confirmada").doesNotContain("La teva");
    }
}
