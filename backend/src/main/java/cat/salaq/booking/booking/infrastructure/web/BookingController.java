package cat.salaq.booking.booking.infrastructure.web;

import cat.salaq.booking.booking.application.BookSessionService;
import cat.salaq.booking.booking.application.CancelBookingService;
import cat.salaq.booking.booking.application.EnrolClientService;
import cat.salaq.booking.booking.application.GetRosterService;
import cat.salaq.booking.booking.application.ListAvailabilityService;
import cat.salaq.booking.booking.application.ListMyBookingsService;
import cat.salaq.booking.booking.application.MyBooking;
import cat.salaq.booking.booking.application.Requester;
import cat.salaq.booking.booking.domain.BookingId;
import cat.salaq.booking.booking.domain.BookingStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Booking endpoints. All of them need a signed-in user (deny by default). */
@RestController
class BookingController {

    record BookingResponse(UUID id, BookingStatus status) {}

    record MyBookingResponse(
            UUID id, UUID sessionId, Instant startsAt, BookingStatus status, String activityName, Integer waitlistPosition) {
        static MyBookingResponse from(MyBooking b) {
            return new MyBookingResponse(
                    b.bookingId(), b.sessionId(), b.startsAt(), b.status(), b.activityName(), b.waitlistPosition());
        }
    }

    record EnrolRequest(@NotNull UUID clientId) {}

    record RosterResponse(
            UUID sessionId, Instant startsAt, int capacity, int roomMaxCapacity, boolean cancelled, List<RosterEntryResponse> entries) {}

    record RosterEntryResponse(
            UUID bookingId, UUID clientId, String displayName, String email, BookingStatus status, int position) {}

    record AvailabilityResponse(UUID sessionId, int confirmed, int waiting) {}

    private final BookSessionService bookSession;
    private final CancelBookingService cancelBooking;
    private final ListMyBookingsService listMyBookings;
    private final ListAvailabilityService listAvailability;
    private final GetRosterService getRoster;
    private final EnrolClientService enrolClient;

    BookingController(
            BookSessionService bookSession,
            CancelBookingService cancelBooking,
            ListMyBookingsService listMyBookings,
            ListAvailabilityService listAvailability,
            GetRosterService getRoster,
            EnrolClientService enrolClient) {
        this.bookSession = bookSession;
        this.cancelBooking = cancelBooking;
        this.listMyBookings = listMyBookings;
        this.listAvailability = listAvailability;
        this.getRoster = getRoster;
        this.enrolClient = enrolClient;
    }

    /** Public, like the calendar: shows how full the sessions are, never who is booked. */
    @GetMapping("/api/sessions/availability")
    List<AvailabilityResponse> availability(@RequestParam Instant from, @RequestParam Instant to) {
        return listAvailability.list(from, to).stream()
                .map(a -> new AvailabilityResponse(a.sessionId(), a.confirmed(), a.waiting()))
                .toList();
    }

    /** Who is in a session: administrators and the session's instructor (403 for anybody else). */
    @GetMapping("/api/sessions/{sessionId}/roster")
    RosterResponse roster(@PathVariable UUID sessionId, @AuthenticationPrincipal Jwt jwt) {
        var roster = getRoster.get(sessionId, requester(jwt));
        return new RosterResponse(
                roster.sessionId(),
                roster.startsAt(),
                roster.capacity(),
                roster.roomMaxCapacity(),
                roster.cancelled(),
                roster.entries().stream()
                        .map(e -> new RosterEntryResponse(e.bookingId(), e.clientId(), e.displayName(), e.email(), e.status(), e.position()))
                        .toList());
    }

    /** The session's instructor or an administrator: put someone in, even above the session's capacity. */
    @PostMapping({"/api/sessions/{sessionId}/roster", "/api/admin/sessions/{sessionId}/bookings"})
    @ResponseStatus(HttpStatus.CREATED)
    BookingResponse enrol(
            @PathVariable UUID sessionId, @Valid @RequestBody EnrolRequest request, @AuthenticationPrincipal Jwt jwt) {
        var booking = enrolClient.enrol(sessionId, request.clientId(), requester(jwt));
        return new BookingResponse(booking.id().value(), booking.status());
    }

    @PostMapping("/api/sessions/{sessionId}/bookings")
    @ResponseStatus(HttpStatus.CREATED)
    BookingResponse book(@PathVariable UUID sessionId, @AuthenticationPrincipal Jwt jwt) {
        var booking = bookSession.book(sessionId, userId(jwt));
        return new BookingResponse(booking.id().value(), booking.status());
    }

    @DeleteMapping("/api/bookings/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void cancel(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        cancelBooking.cancel(new BookingId(id), requester(jwt));
    }

    @GetMapping("/api/me/bookings")
    List<MyBookingResponse> mine(@AuthenticationPrincipal Jwt jwt) {
        return listMyBookings.list(userId(jwt)).stream().map(MyBookingResponse::from).toList();
    }

    private static Requester requester(Jwt jwt) {
        return new Requester(userId(jwt), isAdmin(jwt), "INSTRUCTOR".equals(jwt.getClaimAsString("role")));
    }

    private static UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }

    private static boolean isAdmin(Jwt jwt) {
        return "ADMIN".equals(jwt.getClaimAsString("role"));
    }
}
