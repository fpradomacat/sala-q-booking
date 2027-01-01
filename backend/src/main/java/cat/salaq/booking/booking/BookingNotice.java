package cat.salaq.booking.booking;

import java.util.UUID;

/**
 * Something that happened to a person's place in a session and that they should be told about.
 * Part of the booking module's public API: the notifications module listens, booking knows
 * nothing about e-mail.
 */
public record BookingNotice(Kind kind, UUID sessionId, UUID clientId) {

    public enum Kind {
        /** The person booked and has a confirmed place. */
        BOOKED,
        /** The session was full, so the person joined the waiting list. */
        WAITLISTED,
        /** A place opened up and the person moved from the waiting list to confirmed. */
        PROMOTED_FROM_WAITLIST,
        /** The studio put the person in the session. */
        ENROLLED_BY_STUDIO,
        /** The studio took the person out of the session. */
        REMOVED_BY_STUDIO,
        /** The person cancelled their own booking. */
        CANCELLED_BY_CLIENT,
        /** The session was cancelled and the person's booking went with it. */
        SESSION_CANCELLED
    }
}
