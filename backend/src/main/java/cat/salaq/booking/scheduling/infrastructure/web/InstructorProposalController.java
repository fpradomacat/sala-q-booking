package cat.salaq.booking.scheduling.infrastructure.web;

import cat.salaq.booking.scheduling.application.ListCatalogService;
import cat.salaq.booking.scheduling.application.ListProposalsService;
import cat.salaq.booking.scheduling.application.Requester;
import cat.salaq.booking.scheduling.application.ResolveProposalService;
import cat.salaq.booking.scheduling.application.ScheduleSessionCommand;
import cat.salaq.booking.scheduling.application.ScheduleSessionService;
import cat.salaq.booking.scheduling.domain.ActivityId;
import cat.salaq.booking.scheduling.domain.RoomId;
import cat.salaq.booking.scheduling.domain.SessionId;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * An instructor proposes sessions and series. They are led by the person asking, never anybody
 * else, stay pending until an administrator confirms them, and are not public meanwhile.
 * Instructors only, in the security configuration.
 */
@RestController
@RequestMapping("/api/instructor/proposals")
class InstructorProposalController {

    /** The instructor is the caller; the capacity is the instructor's own decision. */
    record ProposeRequest(
            UUID activityId,
            @Size(max = 100) String activityName,
            @Min(5) @Max(480) Integer durationMinutes,
            UUID roomId,
            @NotNull Instant startsAt,
            @Min(1) Integer capacity,
            @Size(max = 2000) String instructions,
            @Valid AdminSchedulingController.RecurrenceRequest recurrence) {}

    record ProposedResponse(UUID id, List<UUID> ids) {}

    private final ScheduleSessionService schedule;
    private final ListProposalsService list;
    private final ResolveProposalService resolve;
    private final ListCatalogService catalog;

    InstructorProposalController(
            ScheduleSessionService schedule,
            ListProposalsService list,
            ResolveProposalService resolve,
            ListCatalogService catalog) {
        this.catalog = catalog;
        this.schedule = schedule;
        this.list = list;
        this.resolve = resolve;
    }

    @GetMapping("/rooms")
    List<AdminSchedulingController.RoomResponse> rooms() {
        return catalog.rooms().stream().map(AdminSchedulingController.RoomResponse::from).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ProposedResponse propose(@Valid @RequestBody ProposeRequest request, @AuthenticationPrincipal Jwt jwt) {
        var ids =
                schedule.propose(
                        new ScheduleSessionCommand(
                                request.activityId() == null ? null : new ActivityId(request.activityId()),
                                request.roomId() == null ? null : new RoomId(request.roomId()),
                                UUID.fromString(jwt.getSubject()),
                                request.startsAt(),
                                request.capacity(),
                                request.instructions(),
                                request.recurrence() == null ? null : request.recurrence().toDomain(),
                                request.activityName(),
                                request.durationMinutes()));
        var values = ids.stream().map(SessionId::value).toList();
        return new ProposedResponse(values.getFirst(), values);
    }

    /** What I proposed that is still pending or was rejected (approved ones are in the calendar). */
    @GetMapping
    List<ProposalResponse> mine(@AuthenticationPrincipal Jwt jwt) {
        return list.ofInstructor(UUID.fromString(jwt.getSubject())).stream().map(ProposalResponse::from).toList();
    }

    /** Takes a pending proposal back (the whole series). */
    @PostMapping("/{id}/withdraw")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void withdraw(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        resolve.withdraw(new SessionId(id), new Requester(UUID.fromString(jwt.getSubject()), false, true));
    }
}
