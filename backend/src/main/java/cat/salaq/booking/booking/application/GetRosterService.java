package cat.salaq.booking.booking.application;

import cat.salaq.booking.booking.domain.Booking;
import cat.salaq.booking.booking.domain.BookingStatus;
import cat.salaq.booking.identity.UserDirectory;
import cat.salaq.booking.identity.UserSummary;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Use case: an administrator or the session's instructor sees who is in the session. */
@Service
@Transactional(readOnly = true)
public class GetRosterService {

    private final SessionBookingsRepository sessions;
    private final UserDirectory users;

    public GetRosterService(SessionBookingsRepository sessions, UserDirectory users) {
        this.sessions = sessions;
        this.users = users;
    }

    public Roster get(UUID sessionId, Requester requester) {
        var session = sessions.inspect(sessionId).orElseThrow(() -> new NotFoundException("Session not found"));
        if (!requester.admin() && !session.instructorId().equals(requester.userId())) {
            throw new ForbiddenException("Only an admin or the session's instructor can see who is in it");
        }
        var active =
                session.bookings().stream()
                        .filter(b -> b.status().isActive())
                        .sorted(
                                Comparator.comparing((Booking b) -> b.status() == BookingStatus.WAITLISTED)
                                        .thenComparingInt(Booking::position))
                        .toList();
        Map<UUID, UserSummary> people =
                users.summaries(active.stream().map(Booking::clientId).toList()).stream()
                        .collect(Collectors.toMap(UserSummary::id, Function.identity()));
        List<Roster.Entry> entries =
                active.stream()
                        .map(
                                b -> {
                                    var person = people.get(b.clientId());
                                    return new Roster.Entry(
                                            b.id().value(),
                                            b.clientId(),
                                            person == null ? "?" : person.displayName(),
                                            requester.admin() && person != null ? person.email() : null,
                                            b.status(),
                                            b.position());
                                })
                        .toList();
        return new Roster(
                session.sessionId(), session.startsAt(), session.capacity(), session.roomMaxCapacity(), session.isCancelled(), entries);
    }
}
