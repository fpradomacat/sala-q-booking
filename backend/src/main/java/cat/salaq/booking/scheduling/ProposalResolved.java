package cat.salaq.booking.scheduling;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** An administrator confirmed or rejected a proposal. {@code reason} is set when it was rejected. */
public record ProposalResolved(
        UUID instructorId,
        String activityName,
        List<Instant> startsAt,
        boolean confirmed,
        String reason,
        boolean openEnded,
        java.time.Duration duration) {}
