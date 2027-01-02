package cat.salaq.booking.scheduling.infrastructure.web;

import cat.salaq.booking.scheduling.application.ChangeSessionCapacityService;
import cat.salaq.booking.scheduling.application.GetSessionService;
import cat.salaq.booking.scheduling.application.ListSessionsService;
import cat.salaq.booking.scheduling.application.Requester;
import cat.salaq.booking.scheduling.domain.SessionId;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import java.time.Instant;
import jakarta.validation.constraints.Size;
import cat.salaq.booking.scheduling.application.SessionScope;
import cat.salaq.booking.scheduling.application.ChangeSessionInstructionsService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Public calendar of sessions. */
@RestController
@RequestMapping("/api/sessions")
class SessionController {

    private final ListSessionsService listSessions;
    private final GetSessionService getSession;
    private final ChangeSessionCapacityService changeCapacity;
    private final ChangeSessionInstructionsService changeInstructions;

    SessionController(
            ListSessionsService listSessions,
            GetSessionService getSession,
            ChangeSessionCapacityService changeCapacity,
            ChangeSessionInstructionsService changeInstructions) {
        this.changeInstructions = changeInstructions;
        this.listSessions = listSessions;
        this.getSession = getSession;
        this.changeCapacity = changeCapacity;
    }

    /** One session; public like the calendar. */
    @GetMapping("/{id}")
    SessionResponse get(@PathVariable UUID id) {
        return SessionResponse.from(getSession.get(new SessionId(id)));
    }

    record ChangeCapacityRequest(@Min(1) int capacity) {}

    /** Admins and the session's own instructor (R11); anybody else gets 403. */
    @PutMapping("/{id}/capacity")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void changeCapacity(
            @PathVariable UUID id,
            @Valid @RequestBody ChangeCapacityRequest request,
            @RequestParam(defaultValue = "THIS") SessionScope scope,
            @AuthenticationPrincipal Jwt jwt) {
        changeCapacity.change(new SessionId(id), request.capacity(), requester(jwt), scope);
    }

    record ChangeInstructionsRequest(@Size(max = 2000) String instructions) {}

    /** Replaces (or, when empty, removes) the special indications. Same rights as the capacity. */
    @PutMapping("/{id}/instructions")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void changeInstructions(
            @PathVariable UUID id,
            @Valid @RequestBody ChangeInstructionsRequest request,
            @RequestParam(defaultValue = "THIS") SessionScope scope,
            @AuthenticationPrincipal Jwt jwt) {
        changeInstructions.change(new SessionId(id), request.instructions(), requester(jwt), scope);
    }

    private static Requester requester(Jwt jwt) {
        return new Requester(
                UUID.fromString(jwt.getSubject()),
                "ADMIN".equals(jwt.getClaimAsString("role")),
                "INSTRUCTOR".equals(jwt.getClaimAsString("role")));
    }

    /** The agenda: what is coming up, a page at a time (administrators: all; instructors: their own), optionally only the activities whose name has `q`. */
    @GetMapping("/upcoming")
    PageResponse<SessionResponse> upcoming(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(name = "q", required = false) String search,
            @AuthenticationPrincipal Jwt jwt) {
        var found = listSessions.upcoming(Instant.now(), requester(jwt), search, page, size);
        return PageResponse.of(found.map(SessionResponse::from));
    }

    /**
     * Sessions starting in {@code [from, to)}, ordered by start time.
     *
     * @param from inclusive, ISO-8601 instant, e.g. {@code 2027-01-11T00:00:00Z}
     * @param to exclusive, ISO-8601 instant
     */
    @GetMapping
    List<SessionResponse> list(@RequestParam Instant from, @RequestParam Instant to) {
        return listSessions.list(from, to).stream().map(SessionResponse::from).toList();
    }
}
