/**
 * Bookings, waiting list and the capacity invariant. Reacts to events published
 * by the scheduling module; never calls it back (see ADR-0002).
 */
@org.springframework.modulith.ApplicationModule(
        displayName = "Booking",
        allowedDependencies = "scheduling")
package cat.salaq.booking.booking;
