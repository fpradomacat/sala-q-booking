package cat.salaq.booking.notifications.application;

import cat.salaq.booking.booking.BookingNotice.Kind;
import cat.salaq.booking.notifications.application.EmailLayout.Action;
import cat.salaq.booking.notifications.application.EmailLayout.Content;
import cat.salaq.booking.notifications.application.EmailLayout.When;
import cat.salaq.booking.notifications.application.EmailLayout.Words;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * The words of each e-mail, in the language the person uses in the app (Catalan or Spanish; anything
 * else falls back to Catalan), with the time in the room's time zone. Each message goes out as plain
 * text and as the designed HTML of {@link EmailLayout}; people are greeted by first name.
 */
final class NoticeMessages {

    private static final ZoneId ROOM_ZONE = ZoneId.of("Europe/Madrid");

    private NoticeMessages() {}

    /** The same text in both languages; {@link #in} picks one. */
    private record Pair(String ca, String es) {
        String in(boolean spanish) {
            return spanish ? es : ca;
        }
    }

    private static Pair p(String ca, String es) {
        return new Pair(ca, es);
    }

    /** What is written in a message: heading, sentence and (optionally) the subject and button. */
    private record Message(Pair subject, Pair heading, Pair text) {}

    static Email compose(
            Kind kind,
            String to,
            String firstName,
            String language,
            String activity,
            Instant startsAt,
            Instant endsAt,
            String instructions,
            String link) {
        var message =
                switch (kind) {
                    case BOOKED ->
                            new Message(
                                    p("Reserva confirmada: " + activity, "Reserva confirmada: " + activity),
                                    p("Reserva confirmada", "Reserva confirmada"),
                                    p("La teva reserva està confirmada.", "Tu reserva está confirmada."));
                    case WAITLISTED ->
                            new Message(
                                    p("Llista d'espera: " + activity, "Lista de espera: " + activity),
                                    p("Ets a la llista d'espera", "Estás en la lista de espera"),
                                    p("La sessió està plena i t'hem posat a la llista d'espera. Si s'allibera una plaça, t'ho direm per correu i la reserva quedarà confirmada.",
                                            "La sesión está llena y te hemos puesto en la lista de espera. Si se libera una plaza, te lo diremos por correo y la reserva quedará confirmada."));
                    case PROMOTED_FROM_WAITLIST ->
                            new Message(
                                    p("Plaça confirmada: " + activity, "Plaza confirmada: " + activity),
                                    p("Plaça confirmada", "Plaza confirmada"),
                                    p("S'ha alliberat una plaça i ja tens la reserva confirmada.",
                                            "Se ha liberado una plaza y ya tienes la reserva confirmada."));
                    case ENROLLED_BY_STUDIO ->
                            new Message(
                                    p("T'hem apuntat a " + activity, "Te hemos apuntado a " + activity),
                                    p("T'hem apuntat a la sessió", "Te hemos apuntado a la sesión"),
                                    p("El centre t'ha apuntat a aquesta sessió.", "El centro te ha apuntado a esta sesión."));
                    case REMOVED_BY_STUDIO ->
                            new Message(
                                    p("Reserva cancel·lada: " + activity, "Reserva cancelada: " + activity),
                                    p("Reserva cancel·lada", "Reserva cancelada"),
                                    p("El centre ha cancel·lat la teva reserva.", "El centro ha cancelado tu reserva."));
                    case CANCELLED_BY_CLIENT ->
                            new Message(
                                    p("Has cancel·lat la reserva: " + activity, "Has cancelado la reserva: " + activity),
                                    p("Reserva cancel·lada", "Reserva cancelada"),
                                    p("Has cancel·lat la teva reserva. Si ha estat un error, pots tornar a reservar des de la web si encara hi ha places.",
                                            "Has cancelado tu reserva. Si ha sido un error, puedes volver a reservar desde la web si aún quedan plazas."));
                    case SESSION_CANCELLED ->
                            new Message(
                                    p("Sessió cancel·lada: " + activity, "Sesión cancelada: " + activity),
                                    p("Sessió cancel·lada", "Sesión cancelada"),
                                    p("Sentim comunicar-te que aquesta sessió s'ha cancel·lat.",
                                            "Lamentamos comunicarte que esta sesión se ha cancelado."));
                };
        boolean withNotes = kind == Kind.BOOKED || kind == Kind.PROMOTED_FROM_WAITLIST || kind == Kind.ENROLLED_BY_STUDIO;
        boolean withLink = kind == Kind.BOOKED || kind == Kind.WAITLISTED || kind == Kind.PROMOTED_FROM_WAITLIST || kind == Kind.ENROLLED_BY_STUDIO;
        var button = withLink && link != null ? new Action(link, p("Veure la classe al calendari", "Ver la clase en el calendario").in(isSpanish(language))) : null;
        return build(language, to, firstName, message, activity, List.of(startsAt), button, withNotes ? instructions : null, null, false, Duration.between(startsAt, endsAt));
    }

    static Email proposalReceived(
            String to, String firstName, String language, String instructor, String activity, List<Instant> dates, int capacity, String link, boolean openEnded, Duration length) {
        var message =
                new Message(
                        p("Proposta de sessió: " + activity, "Propuesta de sesión: " + activity),
                        p("Nova proposta de sessió", "Nueva propuesta de sesión"),
                        p("%s proposa aquesta sessió. L'aforament de %d persones l'ha decidit la persona instructora. Revisa-ho i confirma-ho o rebutja-ho."
                                        .formatted(instructor, capacity),
                                "%s propone esta sesión. El aforo de %d personas lo ha decidido la persona instructora. Revísalo y confírmalo o recházalo."
                                        .formatted(instructor, capacity)));
        return build(language, to, firstName, message, activity, dates, new Action(link, p("Revisar la proposta", "Revisar la propuesta").in(isSpanish(language))), null, null, openEnded, length);
    }

    static Email proposalResolved(
            String to, String firstName, String language, String activity, List<Instant> dates, boolean confirmed, String reason, boolean openEnded, Duration length) {
        if (confirmed) {
            var message =
                    new Message(
                            p("Proposta confirmada: " + activity, "Propuesta confirmada: " + activity),
                            p("Proposta confirmada", "Propuesta confirmada"),
                            p("S'ha confirmat la teva proposta. Ja és al calendari i es pot reservar.",
                                    "Se ha confirmado tu propuesta. Ya está en el calendario y se puede reservar."));
            return build(language, to, firstName, message, activity, dates, null, null, null, openEnded, length);
        }
        var message =
                new Message(
                        p("Proposta rebutjada: " + activity, "Propuesta rechazada: " + activity),
                        p("Proposta rebutjada", "Propuesta rechazada"),
                        p("S'ha rebutjat la teva proposta.", "Se ha rechazado tu propuesta."));
        return build(language, to, firstName, message, activity, dates, null, null, reason, openEnded, length);
    }

    static Email verification(String to, String firstName, String language, String link) {
        var message =
                new Message(
                        p("Confirma el teu correu", "Confirma tu correo"),
                        p("Confirma el teu correu", "Confirma tu correo"),
                        p("Gràcies per crear el teu compte a Sala Q. Confirma el teu correu per poder reservar. L'enllaç caduca d'aquí a 24 hores.",
                                "Gracias por crear tu cuenta en Sala Q. Confirma tu correo para poder reservar. El enlace caduca en 24 horas."));
        return build(language, to, firstName, message, null, null, new Action(link, p("Confirmar el correu", "Confirmar el correo").in(isSpanish(language))), null, null, false, Duration.ZERO);
    }

    static Email passwordReset(String to, String firstName, String language, String link) {
        var message =
                new Message(
                        p("Restableix la contrasenya", "Restablece tu contraseña"),
                        p("Restableix la contrasenya", "Restablece tu contraseña"),
                        p("Hem rebut una sol·licitud per canviar la contrasenya de Sala Q. L'enllaç caduca d'aquí a 1 hora. Si no l'has demanat tu, ignora aquest missatge.",
                                "Hemos recibido una solicitud para cambiar tu contraseña de Sala Q. El enlace caduca en 1 hora. Si no la has pedido tú, ignora este mensaje."));
        return build(language, to, firstName, message, null, null, new Action(link, p("Canviar la contrasenya", "Cambiar la contraseña").in(isSpanish(language))), null, null, false, Duration.ZERO);
    }

    private static boolean isSpanish(String language) {
        return "es".equals(language);
    }

    /**
     * @param action the button, or null
     * @param notes the instructor's indications, or null
     * @param reason why a proposal was rejected, or null
     */
    private static Email build(
            String language, String to, String name, Message message, String activity, List<Instant> dates, Action action, String notes, String reason, boolean openEnded, Duration length) {
        boolean es = isSpanish(language);
        var lang = es ? "es" : "ca";
        var when = dates == null ? null : when(dates, lang, openEnded, length);
        var words = new Words(message.heading().in(es), message.text().in(es));
        var noteTitle = reason != null ? (es ? "Motivo" : "Motiu") : (es ? "Indicaciones de la sesión" : "Indicacions de la sessió");
        var note = reason != null ? reason : (notes == null || notes.isBlank() ? null : notes);
        var subject = message.subject().in(es);
        var html =
                EmailLayout.render(
                        new Content(
                                lang, subject, name, activity, when, words, action, noteTitle, note,
                                es ? "Fecha y hora" : "Data i hora",
                                es ? "Mensaje automático" : "Missatge automàtic"));
        return new Email(to, subject, text(es, name, activity, when, words, action, noteTitle, note), html);
    }

    /** The same message without design, for clients that do not show HTML. */
    private static String text(
            boolean es, String name, String activity, When when, Words words, Action action, String noteTitle, String note) {
        var out = new StringBuilder("Hola ").append(name).append(",\n\n");
        if (activity != null) {
            out.append(activity).append('\n');
        }
        if (when != null) {
            out.append(when.day()).append(" · ").append(when.time());
            if (when.more() != null) {
                out.append(" (").append(when.more()).append(')');
            }
            out.append("\n\n");
        }
        out.append(words.text()).append('\n');
        if (action != null) {
            out.append(action.url()).append('\n');
        }
        if (note != null) {
            out.append('\n').append(noteTitle).append(":\n").append(note).append('\n');
        }
        return out.append("\nSala Q\n").toString();
    }

    /** The first date, and how many more when it is a series. */
    private static When when(List<Instant> dates, String language, boolean openEnded, Duration length) {
        var first = dates.getFirst();
        var more = dates.size() - 1;
        boolean es = language.equals("es");
        var pattern = es ? "EEEE d 'de' MMMM" : "EEEE d MMMM";
        var day = DateTimeFormatter.ofPattern(pattern, Locale.forLanguageTag(language)).withZone(ROOM_ZONE).format(first);
        var hours = DateTimeFormatter.ofPattern("HH:mm").withZone(ROOM_ZONE);
        // "18:30 – 19:30 h": when it ends matters as much as when it starts
        var time = (length.isPositive() ? hours.format(first) + " – " + hours.format(first.plus(length)) : hours.format(first)) + " h";
        if (openEnded) {
            return new When(day, time, es ? "y se repite, sin fecha de fin" : "i es repeteix, sense data de fi");
        }
        return new When(day, time, more == 0 ? null : (es ? "y %d sesiones más" : "i %d sessions més").formatted(more));
    }
}
