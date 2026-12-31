package cat.salaq.booking.scheduling.application;

import java.util.UUID;

/**
 * Who is asking: the signed-in user, whether they are an administrator and whether they
 * are an instructor (a former instructor keeps no rights over the sessions they once led).
 */
public record Requester(UUID userId, boolean admin, boolean instructor) {

    /** May this person run a session led by {@code instructorId}? */
    public boolean mayRun(UUID instructorId) {
        return admin || (instructor && userId.equals(instructorId));
    }
}
