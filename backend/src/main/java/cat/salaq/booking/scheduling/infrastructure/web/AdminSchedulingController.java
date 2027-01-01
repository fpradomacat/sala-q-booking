package cat.salaq.booking.scheduling.infrastructure.web;

import cat.salaq.booking.scheduling.application.ActivityPhotoService;
import cat.salaq.booking.scheduling.application.CancelSessionService;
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

    record ScheduleSessionRequest(
            UUID activityId,
            @Size(max = 100) String activityName,
            @Min(5) @Max(480) Integer durationMinutes,
            UUID roomId,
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

    /** An instructor's activity; {@code photoVersion} is null without a picture. */
    record ActivityResponse(
            UUID id, UUID ownerId, String name, String description, int defaultCapacity, int durationMinutes, Long photoVersion) {
        static ActivityResponse from(Activity a, Long photoVersion) {
            return new ActivityResponse(
                    a.id().value(), a.ownerId(), a.name(), a.description(), a.defaultCapacity(), (int) a.duration().toMinutes(), photoVersion);
        }

        static List<ActivityResponse> all(List<Activity> activities, ActivityPhotoService photos) {
            var versions = photos.versions(activities.stream().map(Activity::id).toList());
            return activities.stream().map(a -> from(a, versions.get(a.id()))).toList();
        }
    }

    record RoomResponse(UUID id, String name, int maxCapacity) {
        static RoomResponse from(Room r) {
            return new RoomResponse(r.id().value(), r.name(), r.maxCapacity());
        }
    }

    private final ScheduleSessionService scheduleSession;
    private final CancelSessionService cancelSession;
    private final ListCatalogService catalog;
    private final ActivityPhotoService photos;

    AdminSchedulingController(
            ScheduleSessionService scheduleSession,
            CancelSessionService cancelSession,
            ListCatalogService catalog,
            ActivityPhotoService photos) {
        this.scheduleSession = scheduleSession;
        this.cancelSession = cancelSession;
        this.catalog = catalog;
        this.photos = photos;
    }

    @GetMapping("/activities")
    List<ActivityResponse> activities() {
        return ActivityResponse.all(catalog.activities(), photos);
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
                                request.activityId() == null ? null : new ActivityId(request.activityId()),
                                request.roomId() == null ? null : new RoomId(request.roomId()),
                                request.instructorId(),
                                request.startsAt(),
                                request.capacity(),
                                request.instructions(),
                                request.recurrence() == null ? null : request.recurrence().toDomain(),
                                request.activityName(),
                                request.durationMinutes()));
        var values = ids.stream().map(SessionId::value).toList();
        return new ScheduledResponse(values.getFirst(), values);
    }

    @PostMapping("/sessions/{id}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void cancelSession(@PathVariable UUID id, @RequestParam(defaultValue = "THIS") SessionScope scope) {
        cancelSession.cancel(new SessionId(id), scope);
    }
}
