package cat.salaq.booking.booking.application;

import java.util.UUID;

/**
 * Who is asking: the signed-in user, whether they are an administrator and whether they
 * are an instructor. A person who used to be an instructor keeps no rights over the sessions
 * they once led: running a session needs the role <em>and</em> being its instructor.
 */
public record Requester(UUID userId, boolean admin, boolean instructor) {

    /** For use cases where instructors have no special rights. */
    public Requester(UUID userId, boolean admin) {
        this(userId, admin, false);
    }

    /** May this person see and run a session led by {@code instructorId}? */
    public boolean mayRun(UUID instructorId) {
        return admin || (instructor && userId.equals(instructorId));
    }
}
