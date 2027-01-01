package cat.salaq.booking.scheduling.application;

/** What a change to a session of a series applies to. */
public enum SessionScope {
    /** Only the session it was asked for. */
    THIS,
    /** That session and every later live session of its series. */
    THIS_AND_FOLLOWING;

    /** The sessions the change applies to, in order; a session outside a series stands alone. */
    java.util.List<cat.salaq.booking.scheduling.domain.Session> targets(
            SessionRepository sessions, cat.salaq.booking.scheduling.domain.Session session) {
        if (this == THIS || session.seriesId() == null) {
            return java.util.List.of(session);
        }
        var following = sessions.findLiveInSeriesFrom(session.seriesId(), session.startsAt());
        return following.isEmpty() ? java.util.List.of(session) : following;
    }
}
