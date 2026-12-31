package cat.salaq.booking.booking.infrastructure.web;

import cat.salaq.booking.booking.application.BookSessionService;
import cat.salaq.booking.booking.application.CancelBookingService;
import cat.salaq.booking.booking.application.ListAvailabilityService;
import cat.salaq.booking.booking.application.ListMyBookingsService;
import cat.salaq.booking.booking.application.MyBooking;
import cat.salaq.booking.booking.application.Requester;
import cat.salaq.booking.booking.domain.BookingId;
import cat.salaq.booking.booking.domain.BookingStatus;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Booking endpoints. All of them need a signed-in user (deny by default). */
@RestController
class BookingController {

    record BookingResponse(UUID id, BookingStatus status) {}

    record MyBookingResponse(UUID id, UUID sessionId, Instant startsAt, BookingStatus status) {
        static MyBookingResponse from(MyBooking b) {
            return new MyBookingResponse(b.bookingId(), b.sessionId(), b.startsAt(), b.status());
        }
    }

    record AvailabilityResponse(UUID sessionId, int confirmed, int waiting) {}

    private final BookSessionService bookSession;
    private final CancelBookingService cancelBooking;
    private final ListMyBookingsService listMyBookings;
    private final ListAvailabilityService listAvailability;

    BookingController(
            BookSessionService bookSession,
            CancelBookingService cancelBooking,
            ListMyBookingsService listMyBookings,
            ListAvailabilityService listAvailability) {
        this.bookSession = bookSession;
        this.cancelBooking = cancelBooking;
        this.listMyBookings = listMyBookings;
        this.listAvailability = listAvailability;
    }

    /** Public, like the calendar: shows how full the sessions are, never who is booked. */
    @GetMapping("/api/sessions/availability")
    List<AvailabilityResponse> availability(@RequestParam Instant from, @RequestParam Instant to) {
        return listAvailability.list(from, to).stream()
                .map(a -> new AvailabilityResponse(a.sessionId(), a.confirmed(), a.waiting()))
                .toList();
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
        cancelBooking.cancel(new BookingId(id), new Requester(userId(jwt), isAdmin(jwt)));
    }

    @GetMapping("/api/me/bookings")
    List<MyBookingResponse> mine(@AuthenticationPrincipal Jwt jwt) {
        return listMyBookings.list(userId(jwt)).stream().map(MyBookingResponse::from).toList();
    }

    private static UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }

    private static boolean isAdmin(Jwt jwt) {
        return "ADMIN".equals(jwt.getClaimAsString("role"));
    }
}
