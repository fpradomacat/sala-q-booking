/**
 * Bookings, waiting list and the capacity invariant. Reacts to events published
 * by the scheduling module; never calls it back (see ADR-0002). Asks identity, through its
 * public API only, for the names of the people on a roster.
 */
@org.springframework.modulith.ApplicationModule(
        displayName = "Booking",
        allowedDependencies = {"scheduling", "identity"})
package cat.salaq.booking.booking;
