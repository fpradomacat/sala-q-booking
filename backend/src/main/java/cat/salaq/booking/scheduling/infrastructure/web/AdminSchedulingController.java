package cat.salaq.booking.scheduling.infrastructure.web;

import cat.salaq.booking.scheduling.application.CancelSessionService;
import cat.salaq.booking.scheduling.application.CreateActivityCommand;
import cat.salaq.booking.scheduling.application.CreateActivityService;
import cat.salaq.booking.scheduling.application.DeleteActivityService;
import cat.salaq.booking.scheduling.application.UpdateActivityService;
import cat.salaq.booking.scheduling.application.ListCatalogService;
import cat.salaq.booking.scheduling.application.ScheduleSessionCommand;
import cat.salaq.booking.scheduling.application.ScheduleSessionService;
import cat.salaq.booking.scheduling.domain.Activity;
import cat.salaq.booking.scheduling.domain.ActivityId;
import cat.salaq.booking.scheduling.domain.Room;
import cat.salaq.booking.scheduling.domain.RoomId;
import cat.salaq.booking.scheduling.domain.SessionId;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import org.springframework.web.bind.annotation.RequestParam;
import cat.salaq.booking.scheduling.application.SessionScope;
import cat.salaq.booking.scheduling.domain.Recurrence;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Calendar administration. Restricted to admins in the security configuration. */
@RestController
@RequestMapping("/api/admin")
class AdminSchedulingController {

    record CreateActivityRequest(
            @NotBlank @Size(max = 120) String name,
            @Size(max = 2000) String description,
            @Min(1) int defaultCapacity,
            @Min(1) @Max(480) int durationMinutes) {}

    record ScheduleSessionRequest(
            @NotNull UUID activityId,
            @NotNull UUID roomId,
            @NotNull UUID instructorId,
            @NotNull Instant startsAt,
            @Min(1) Integer capacity,
            @Size(max = 2000) String instructions,
            @Valid RecurrenceRequest recurrence) {}

    /** {@code type} is ONCE, WEEKLY or MONTHLY; a repeating series gives a count or a last date. */
    record RecurrenceRequest(@NotNull Recurrence.Kind type, @Min(1) @Max(Recurrence.MAX_OCCURRENCES) Integer count, LocalDate until) {

        Recurrence toDomain() {
            return new Recurrence(type, count, until);
        }
    }

    /** {@code id} is the first session; {@code ids} are all of them, in date order. */
    record ScheduledResponse(UUID id, List<UUID> ids) {}

    record IdResponse(UUID id) {}

    record ActivityResponse(UUID id, String name, String description, int defaultCapacity, int durationMinutes) {
        static ActivityResponse from(Activity a) {
            return new ActivityResponse(a.id().value(), a.name(), a.description(), a.defaultCapacity(), (int) a.duration().toMinutes());
        }
    }

    record RoomResponse(UUID id, String name, int maxCapacity) {
        static RoomResponse from(Room r) {
            return new RoomResponse(r.id().value(), r.name(), r.maxCapacity());
        }
    }

    private final CreateActivityService createActivity;
    private final ScheduleSessionService scheduleSession;
    private final CancelSessionService cancelSession;
    private final ListCatalogService catalog;
    private final UpdateActivityService updateActivity;
    private final DeleteActivityService deleteActivity;

    AdminSchedulingController(
            CreateActivityService createActivity,
            ScheduleSessionService scheduleSession,
            CancelSessionService cancelSession,
            ListCatalogService catalog,
            UpdateActivityService updateActivity,
            DeleteActivityService deleteActivity) {
        this.createActivity = createActivity;
        this.scheduleSession = scheduleSession;
        this.cancelSession = cancelSession;
        this.catalog = catalog;
        this.updateActivity = updateActivity;
        this.deleteActivity = deleteActivity;
    }

    @GetMapping("/activities")
    List<ActivityResponse> activities() {
        return catalog.activities().stream().map(ActivityResponse::from).toList();
    }

    @PostMapping("/activities")
    @ResponseStatus(HttpStatus.CREATED)
    IdResponse createActivity(@Valid @RequestBody CreateActivityRequest request) {
        var id =
                createActivity.create(
                        new CreateActivityCommand(
                                request.name(), request.description(), request.defaultCapacity(), request.durationMinutes()));
        return new IdResponse(id.value());
    }

    @PutMapping("/activities/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void updateActivity(@PathVariable UUID id, @Valid @RequestBody CreateActivityRequest request) {
        updateActivity.update(
                new ActivityId(id),
                new CreateActivityCommand(
                        request.name(), request.description(), request.defaultCapacity(), request.durationMinutes()));
    }

    @DeleteMapping("/activities/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteActivity(@PathVariable UUID id) {
        deleteActivity.delete(new ActivityId(id));
    }

    @GetMapping("/rooms")
    List<RoomResponse> rooms() {
        return catalog.rooms().stream().map(RoomResponse::from).toList();
    }

    @PostMapping("/sessions")
    @ResponseStatus(HttpStatus.CREATED)
    ScheduledResponse scheduleSession(@Valid @RequestBody ScheduleSessionRequest request) {
        var ids =
                scheduleSession.scheduleAll(
                        new ScheduleSessionCommand(
                                new ActivityId(request.activityId()),
                                new RoomId(request.roomId()),
                                request.instructorId(),
                                request.startsAt(),
                                request.capacity(),
                                request.instructions(),
                                request.recurrence() == null ? null : request.recurrence().toDomain()));
        var values = ids.stream().map(SessionId::value).toList();
        return new ScheduledResponse(values.getFirst(), values);
    }

    @PostMapping("/sessions/{id}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void cancelSession(@PathVariable UUID id, @RequestParam(defaultValue = "THIS") SessionScope scope) {
        cancelSession.cancel(new SessionId(id), scope);
    }
}
