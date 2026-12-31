package cat.salaq.booking.booking.application;

import cat.salaq.booking.booking.domain.Booking;
import cat.salaq.booking.booking.domain.BookingStatus;
import cat.salaq.booking.scheduling.SessionLookup;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Use case: a client sees their own bookings, with what each session is and their place in the queue. */
@Service
@Transactional(readOnly = true)
public class ListMyBookingsService {

    private final SessionBookingsRepository sessions;
    private final SessionLookup lookup;

    public ListMyBookingsService(SessionBookingsRepository sessions, SessionLookup lookup) {
        this.sessions = sessions;
        this.lookup = lookup;
    }

    public List<MyBooking> list(UUID clientId) {
        return sessions.findByClient(clientId).stream().map(this::describe).toList();
    }

    private MyBooking describe(MyBooking booking) {
        var name = lookup.find(booking.sessionId()).map(SessionLookup.SessionInfo::activityName).orElse(null);
        return booking.described(name, booking.status() == BookingStatus.WAITLISTED ? queuePlace(booking) : null);
    }

    /** 1-based: how many people are waiting ahead of this booking, plus one. */
    private Integer queuePlace(MyBooking booking) {
        return sessions.inspect(booking.sessionId())
                .map(
                        session -> {
                            var waiting =
                                    session.waitingList().stream()
                                            .sorted(Comparator.comparingInt(Booking::position))
                                            .toList();
                            for (int i = 0; i < waiting.size(); i++) {
                                if (waiting.get(i).id().value().equals(booking.bookingId())) {
                                    return i + 1;
                                }
                            }
                            return null;
                        })
                .orElse(null);
    }
}
