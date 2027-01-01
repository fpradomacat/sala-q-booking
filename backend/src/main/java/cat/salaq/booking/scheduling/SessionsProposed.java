package cat.salaq.booking.scheduling;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** An instructor proposed a session or a series; an administrator has to decide. Published on commit. */
public record SessionsProposed(
        UUID instructorId,
        String activityName,
        List<Instant> startsAt,
        int capacity,
        boolean openEnded,
        java.time.Duration duration) {}
