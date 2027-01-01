package cat.salaq.booking.notifications.application;

import cat.salaq.booking.booking.BookingNotice.Kind;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * The words of each e-mail. The person's language is not stored yet, so every message is in
 * Catalan followed by Spanish, with the time in the room's time zone.
 */
final class NoticeMessages {

    private static final ZoneId ROOM_ZONE = ZoneId.of("Europe/Madrid");

    private NoticeMessages() {}

    static Email compose(Kind kind, String to, String name, String activity, Instant startsAt, String instructions) {
        var ca = format(startsAt, "ca");
        var es = format(startsAt, "es");
        var notes = instructions == null ? "" : instructions;
        return switch (kind) {
            case BOOKED ->
                    withIndications(
                            email(to, name, "Reserva confirmada: " + activity + " / Reserva confirmada: " + activity,
                                    "La teva reserva està confirmada: %s, %s.".formatted(activity, ca),
                                    "Tu reserva está confirmada: %s, %s.".formatted(activity, es)),
                            notes);
            case PROMOTED_FROM_WAITLIST ->
                    withIndications(
                            email(to, name, "Plaça confirmada: " + activity + " / Plaza confirmada: " + activity,
                                    "S'ha alliberat una plaça i ja tens la reserva confirmada: %s, %s."
                                            .formatted(activity, ca),
                                    "Se ha liberado una plaza y ya tienes la reserva confirmada: %s, %s."
                                            .formatted(activity, es)),
                            notes);
            case ENROLLED_BY_STUDIO ->
                    withIndications(
                            email(to, name, "T'hem apuntat a " + activity + " / Te hemos apuntado a " + activity,
                                    "El centre t'ha apuntat a %s, %s.".formatted(activity, ca),
                                    "El centro te ha apuntado a %s, %s.".formatted(activity, es)),
                            notes);
            case REMOVED_BY_STUDIO ->
                    email(to, name, "Reserva cancel·lada: " + activity + " / Reserva cancelada: " + activity,
                            "El centre ha cancel·lat la teva reserva de %s, %s.".formatted(activity, ca),
                            "El centro ha cancelado tu reserva de %s, %s.".formatted(activity, es));
            case SESSION_CANCELLED ->
                    email(to, name, "Sessió cancel·lada: " + activity + " / Sesión cancelada: " + activity,
                            "Sentim comunicar-te que la sessió de %s, %s s'ha cancel·lat.".formatted(activity, ca),
                            "Lamentamos comunicarte que la sesión de %s, %s se ha cancelado.".formatted(activity, es));
        };
    }

    /** Adds the instructor's indications (as written, in one language) to a confirmation. */
    private static Email withIndications(Email email, String instructions) {
        if (instructions.isBlank()) {
            return email;
        }
        var extra = "%n%n---%n%nIndicacions de la sessió / Indicaciones de la sesión:%n%s%n".formatted(instructions);
        return new Email(email.to(), email.subject(), email.body() + extra);
    }

    static Email verification(String to, String name, String link) {
        return email(
                to,
                name,
                "Confirma el teu correu / Confirma tu correo",
                "Gràcies per crear el teu compte a Sala Q. Confirma el teu correu per poder reservar:\n%s\n\nL'enllaç caduca d'aquí a 24 hores.".formatted(link),
                "Gracias por crear tu cuenta en Sala Q. Confirma tu correo para poder reservar:\n%s\n\nEl enlace caduca en 24 horas.".formatted(link));
    }

    static Email passwordReset(String to, String name, String link) {
        return email(
                to,
                name,
                "Restableix la contrasenya / Restablece tu contraseña",
                "Hem rebut una sol·licitud per canviar la contrasenya de Sala Q:\n%s\n\nL'enllaç caduca d'aquí a 1 hora. Si no l'has demanat tu, ignora aquest missatge.".formatted(link),
                "Hemos recibido una solicitud para cambiar tu contraseña de Sala Q:\n%s\n\nEl enlace caduca en 1 hora. Si no la has pedido tú, ignora este mensaje.".formatted(link));
    }

    private static Email email(String to, String name, String subject, String catalan, String spanish) {
        var body = "Hola %s,%n%n%s%n%n---%n%n%s%n%nSala Q%n".formatted(name, catalan, spanish);
        return new Email(to, subject, body);
    }

    private static String format(Instant instant, String language) {
        var pattern = language.equals("ca") ? "EEEE d MMMM 'a les' HH:mm" : "EEEE d 'de' MMMM 'a las' HH:mm";
        return DateTimeFormatter.ofPattern(pattern, Locale.forLanguageTag(language))
                .withZone(ROOM_ZONE)
                .format(instant);
    }
}
