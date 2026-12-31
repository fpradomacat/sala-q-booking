package cat.salaq.booking.identity;

import java.util.UUID;

/** What other modules may know about a person: who they are, nothing secret. */
public record UserSummary(UUID id, String displayName, String email) {}
