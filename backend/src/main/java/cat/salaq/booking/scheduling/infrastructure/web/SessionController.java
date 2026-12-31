package cat.salaq.booking.scheduling.infrastructure.web;

import cat.salaq.booking.scheduling.application.ListSessionsService;
import java.time.Instant;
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

    SessionController(ListSessionsService listSessions) {
        this.listSessions = listSessions;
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
