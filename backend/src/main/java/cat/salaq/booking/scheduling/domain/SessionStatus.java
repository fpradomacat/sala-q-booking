package cat.salaq.booking.scheduling.domain;

public enum SessionStatus {
    /** Public and bookable. */
    SCHEDULED,
    CANCELLED,
    /** Proposed by an instructor; holds its slot but is not public until an administrator confirms it. */
    PENDING_APPROVAL,
    /** An administrator turned the proposal down, with a reason. */
    REJECTED;

    /** Whether the session occupies its room and its instructor. */
    public boolean holdsItsSlot() {
        return this == SCHEDULED || this == PENDING_APPROVAL;
    }
}
