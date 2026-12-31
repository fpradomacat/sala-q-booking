package cat.salaq.booking.booking.application;

import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Use case: a client sees their own bookings. */
@Service
@Transactional(readOnly = true)
public class ListMyBookingsService {

    private final SessionBookingsRepository sessions;

    public ListMyBookingsService(SessionBookingsRepository sessions) {
        this.sessions = sessions;
    }

    public List<MyBooking> list(UUID clientId) {
        return sessions.findByClient(clientId);
    }
}
