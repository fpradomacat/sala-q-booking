package cat.salaq.booking.booking.domain;

/** See the state diagram in docs/domain.md. */
public enum BookingStatus {
    CONFIRMED,
    WAITLISTED,
    /** The client (or an admin) cancelled, or the client left the waiting list. */
    CANCELLED,
    /** The studio cancelled the session; never counts against the client. */
    CANCELLED_BY_STUDIO;

    /** Holds a spot or a place in the queue. */
    public boolean isActive() {
        return this == CONFIRMED || this == WAITLISTED;
    }
}
