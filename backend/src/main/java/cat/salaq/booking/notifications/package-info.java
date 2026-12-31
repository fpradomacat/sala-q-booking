/**
 * E-mail notifications. Listens to events published by other modules (booking) and asks
 * identity and scheduling, through their public APIs, who and what they are about.
 */
@org.springframework.modulith.ApplicationModule(
        displayName = "Notifications",
        allowedDependencies = {"booking", "identity", "scheduling"})
package cat.salaq.booking.notifications;
