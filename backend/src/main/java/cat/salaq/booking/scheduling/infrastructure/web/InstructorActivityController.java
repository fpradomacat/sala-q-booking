package cat.salaq.booking.scheduling.infrastructure.web;

import cat.salaq.booking.scheduling.application.ActivityPhotoService;
import cat.salaq.booking.scheduling.application.CreateActivityCommand;
import cat.salaq.booking.scheduling.application.MyActivitiesService;
import cat.salaq.booking.scheduling.application.Requester;
import cat.salaq.booking.scheduling.domain.ActivityId;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** An instructor's own activities. Instructors only, in the security configuration. */
@RestController
@RequestMapping("/api/instructor/activities")
class InstructorActivityController {

    record ActivityRequest(
            @NotBlank @Size(max = 120) String name,
            @Size(max = 2000) String description,
            @Min(1) int defaultCapacity,
            @Min(1) @Max(480) int durationMinutes) {

        CreateActivityCommand toCommand() {
            return new CreateActivityCommand(name, description, defaultCapacity, durationMinutes);
        }
    }

    record IdResponse(UUID id) {}

    private final MyActivitiesService activities;
    private final ActivityPhotoService photos;

    InstructorActivityController(MyActivitiesService activities, ActivityPhotoService photos) {
        this.activities = activities;
        this.photos = photos;
    }

    @GetMapping
    List<AdminSchedulingController.ActivityResponse> mine(@AuthenticationPrincipal Jwt jwt) {
        return AdminSchedulingController.ActivityResponse.all(activities.of(requester(jwt)), photos);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    IdResponse create(@Valid @RequestBody ActivityRequest request, @AuthenticationPrincipal Jwt jwt) {
        return new IdResponse(activities.create(requester(jwt), request.toCommand()).value());
    }

    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void update(@PathVariable UUID id, @Valid @RequestBody ActivityRequest request, @AuthenticationPrincipal Jwt jwt) {
        activities.update(requester(jwt), new ActivityId(id), request.toCommand());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        activities.delete(requester(jwt), new ActivityId(id));
    }

    private static Requester requester(Jwt jwt) {
        return new Requester(UUID.fromString(jwt.getSubject()), false, true);
    }
}
