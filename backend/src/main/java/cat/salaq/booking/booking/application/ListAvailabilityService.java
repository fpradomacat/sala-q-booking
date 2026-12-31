package cat.salaq.booking.booking.application;

import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Use case: anyone can see how full the sessions of a period are. */
@Service
@Transactional(readOnly = true)
public class ListAvailabilityService {

    private final SessionBookingsRepository sessions;

    public ListAvailabilityService(SessionBookingsRepository sessions) {
        this.sessions = sessions;
    }

    public List<SessionAvailability> list(Instant from, Instant to) {
        if (!from.isBefore(to)) {
            throw new IllegalArgumentException("'from' must be before 'to'");
        }
        return sessions.findAvailability(from, to);
    }
}
