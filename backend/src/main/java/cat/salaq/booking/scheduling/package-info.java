/**
 * Rooms, activities, recurrence series and sessions. Publishes session events
 * consumed by the booking module. Asks identity (through its public API only)
 * whether someone may lead sessions.
 */
@org.springframework.modulith.ApplicationModule(
        displayName = "Scheduling",
        allowedDependencies = {"identity", "media"})
package cat.salaq.booking.scheduling;
