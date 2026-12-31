package cat.salaq.booking.scheduling.application;

public record CreateActivityCommand(String name, String description, int defaultCapacity, int durationMinutes) {}
