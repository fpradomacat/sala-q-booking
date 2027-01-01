package cat.salaq.booking.notifications.application;

import cat.salaq.booking.booking.BookingNotice.Kind;
import cat.salaq.booking.notifications.application.EmailLayout.Action;
import cat.salaq.booking.notifications.application.EmailLayout.Content;
import cat.salaq.booking.notifications.application.EmailLayout.When;
import cat.salaq.booking.notifications.application.EmailLayout.Words;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * The words of each e-mail. The person's language is not stored yet, so every message is in
 * Catalan followed by Spanish, with the time in the room's time zone. Each message goes out as
 * plain text and as the designed HTML of {@link EmailLayout}; people are greeted by first name.
 */
final class NoticeMessages {

    private static final ZoneId ROOM_ZONE = ZoneId.of("Europe/Madrid");

    private NoticeMessages() {}

    static Email compose(Kind kind, String to, String firstName, String activity, Instant startsAt, String instructions) {
        var when = when(List.of(startsAt));
        var notes = instructions == null ? "" : instructions;
        return switch (kind) {
            case BOOKED ->
                    build(to, firstName, "Reserva confirmada: " + activity + " / Reserva confirmada: " + activity, activity, when,
                            new Words("Reserva confirmada", "La teva reserva està confirmada."),
                            new Words("Reserva confirmada", "Tu reserva está confirmada."),
                            null, notes);
            case PROMOTED_FROM_WAITLIST ->
                    build(to, firstName, "Plaça confirmada: " + activity + " / Plaza confirmada: " + activity, activity, when,
                            new Words("Plaça confirmada", "S'ha alliberat una plaça i ja tens la reserva confirmada."),
                            new Words("Plaza confirmada", "Se ha liberado una plaza y ya tienes la reserva confirmada."),
                            null, notes);
            case ENROLLED_BY_STUDIO ->
                    build(to, firstName, "T'hem apuntat a " + activity + " / Te hemos apuntado a " + activity, activity, when,
                            new Words("T'hem apuntat a la sessió", "El centre t'ha apuntat a aquesta sessió."),
                            new Words("Te hemos apuntado a la sesión", "El centro te ha apuntado a esta sesión."),
                            null, notes);
            case REMOVED_BY_STUDIO ->
                    build(to, firstName, "Reserva cancel·lada: " + activity + " / Reserva cancelada: " + activity, activity, when,
                            new Words("Reserva cancel·lada", "El centre ha cancel·lat la teva reserva."),
                            new Words("Reserva cancelada", "El centro ha cancelado tu reserva."),
                            null, "");
            case CANCELLED_BY_CLIENT ->
                    build(to, firstName, "Has cancel·lat la reserva: " + activity + " / Has cancelado la reserva: " + activity, activity, when,
                            new Words("Reserva cancel·lada", "Has cancel·lat la teva reserva. Si ha estat un error, pots tornar a reservar des de la web si encara hi ha places."),
                            new Words("Reserva cancelada", "Has cancelado tu reserva. Si ha sido un error, puedes volver a reservar desde la web si aún quedan plazas."),
                            null, "");
            case SESSION_CANCELLED ->
                    build(to, firstName, "Sessió cancel·lada: " + activity + " / Sesión cancelada: " + activity, activity, when,
                            new Words("Sessió cancel·lada", "Sentim comunicar-te que aquesta sessió s'ha cancel·lat."),
                            new Words("Sesión cancelada", "Lamentamos comunicarte que esta sesión se ha cancelado."),
                            null, "");
        };
    }

    static Email proposalReceived(
            String to, String firstName, String instructor, String activity, List<Instant> dates, int capacity, String link) {
        return build(to, firstName,
                "Proposta de sessió: " + activity + " / Propuesta de sesión: " + activity, activity, when(dates),
                new Words("Nova proposta de sessió",
                        "%s proposa aquesta sessió. L'aforament de %d persones l'ha decidit la persona instructora. Revisa-ho i confirma-ho o rebutja-ho."
                                .formatted(instructor, capacity)),
                new Words("Nueva propuesta de sesión",
                        "%s propone esta sesión. El aforo de %d personas lo ha decidido la persona instructora. Revísalo y confírmalo o recházalo."
                                .formatted(instructor, capacity)),
                new Action(link, "Revisar la proposta", "Revisar la propuesta"), "");
    }

    static Email proposalResolved(
            String to, String firstName, String activity, List<Instant> dates, boolean confirmed, String reason) {
        if (confirmed) {
            return build(to, firstName,
                    "Proposta confirmada: " + activity + " / Propuesta confirmada: " + activity, activity, when(dates),
                    new Words("Proposta confirmada", "S'ha confirmat la teva proposta. Ja és al calendari i es pot reservar."),
                    new Words("Propuesta confirmada", "Se ha confirmado tu propuesta. Ya está en el calendario y se puede reservar."),
                    null, "");
        }
        return build(to, firstName,
                "Proposta rebutjada: " + activity + " / Propuesta rechazada: " + activity, activity, when(dates),
                new Words("Proposta rebutjada", "S'ha rebutjat la teva proposta."),
                new Words("Propuesta rechazada", "Se ha rechazado tu propuesta."),
                null, "Motiu · Motivo", reason);
    }

    static Email verification(String to, String firstName, String link) {
        return build(to, firstName, "Confirma el teu correu / Confirma tu correo", null, null,
                new Words("Confirma el teu correu",
                        "Gràcies per crear el teu compte a Sala Q. Confirma el teu correu per poder reservar. L'enllaç caduca d'aquí a 24 hores."),
                new Words("Confirma tu correo",
                        "Gracias por crear tu cuenta en Sala Q. Confirma tu correo para poder reservar. El enlace caduca en 24 horas."),
                new Action(link, "Confirmar el correu", "Confirmar el correo"), "");
    }

    static Email passwordReset(String to, String firstName, String link) {
        return build(to, firstName, "Restableix la contrasenya / Restablece tu contraseña", null, null,
                new Words("Restableix la contrasenya",
                        "Hem rebut una sol·licitud per canviar la contrasenya de Sala Q. L'enllaç caduca d'aquí a 1 hora. Si no l'has demanat tu, ignora aquest missatge."),
                new Words("Restablece tu contraseña",
                        "Hemos recibido una solicitud para cambiar tu contraseña de Sala Q. El enlace caduca en 1 hora. Si no la has pedido tú, ignora este mensaje."),
                new Action(link, "Canviar la contrasenya", "Cambiar la contraseña"), "");
    }

    private static Email build(
            String to, String name, String subject, String activity, When when, Words ca, Words es, Action action, String indications) {
        return build(to, name, subject, activity, when, ca, es, action, "Indicacions de la sessió · Indicaciones de la sesión", indications);
    }

    private static Email build(
            String to, String name, String subject, String activity, When when, Words ca, Words es, Action action,
            String noteTitle, String note) {
        var html = EmailLayout.render(new Content(subject, name, activity, when, ca, es, action, noteTitle, note));
        return new Email(to, subject, text(name, activity, when, ca, es, action, noteTitle, note), html);
    }

    /** The same message without design, for clients that do not show HTML. */
    private static String text(
            String name, String activity, When when, Words ca, Words es, Action action, String noteTitle, String note) {
        var out = new StringBuilder("Hola ").append(name).append(",\n\n");
        if (activity != null) {
            out.append(activity).append('\n');
        }
        if (when != null) {
            out.append(when.dayCa()).append(" · ").append(when.time());
            if (when.moreCa() != null) {
                out.append(" (").append(when.moreCa()).append(')');
            }
            out.append("\n\n");
        }
        out.append(ca.text()).append('\n');
        if (action != null) {
            out.append(action.url()).append('\n');
        }
        out.append("\n---\n\n");
        if (when != null) {
            out.append(when.dayEs()).append(" · ").append(when.time());
            if (when.moreEs() != null) {
                out.append(" (").append(when.moreEs()).append(')');
            }
            out.append("\n\n");
        }
        out.append(es.text()).append('\n');
        if (action != null) {
            out.append(action.url()).append('\n');
        }
        if (note != null && !note.isBlank()) {
            out.append("\n---\n\n").append(noteTitle).append(":\n").append(note).append('\n');
        }
        return out.append("\nSala Q\n").toString();
    }

    /** The first date in both languages, and how many more when it is a series. */
    private static When when(List<Instant> dates) {
        var first = dates.getFirst();
        var more = dates.size() - 1;
        return new When(
                day(first, "ca"),
                day(first, "es"),
                DateTimeFormatter.ofPattern("HH:mm").withZone(ROOM_ZONE).format(first),
                more == 0 ? null : "i %d sessions més".formatted(more),
                more == 0 ? null : "y %d sesiones más".formatted(more));
    }

    private static String day(Instant instant, String language) {
        var pattern = language.equals("ca") ? "EEEE d MMMM" : "EEEE d 'de' MMMM";
        return DateTimeFormatter.ofPattern(pattern, Locale.forLanguageTag(language)).withZone(ROOM_ZONE).format(instant);
    }
}
