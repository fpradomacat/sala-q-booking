package cat.salaq.booking.booking.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Aggregate root: a session as booking sees it, with its bookings and waiting list.
 * Every change goes through this class, so the capacity rule (R1) is enforced in one
 * place; the persistence layer protects it against concurrent changes with a version.
 */
public final class SessionBookings {

    private final UUID sessionId;
    private final UUID instructorId;
    private final Instant startsAt;
    private final int roomMaxCapacity;
    private int capacity;
    private boolean cancelled;
    private final List<Booking> bookings;

    private SessionBookings(
            UUID sessionId,
            UUID instructorId,
            Instant startsAt,
            int capacity,
            int roomMaxCapacity,
            boolean cancelled,
            List<Booking> bookings) {
        this.sessionId = sessionId;
        this.instructorId = instructorId;
        this.startsAt = startsAt;
        this.capacity = capacity;
        this.roomMaxCapacity = roomMaxCapacity;
        this.cancelled = cancelled;
        this.bookings = new ArrayList<>(bookings);
    }

    /** A session that has just been scheduled: nobody has booked yet. */
    public static SessionBookings open(
            UUID sessionId, UUID instructorId, Instant startsAt, int capacity, int roomMaxCapacity) {
        if (capacity < 1) {
            throw new RuleViolationException("Capacity must be at least 1");
        }
        if (capacity > roomMaxCapacity) {
            throw new RuleViolationException("Capacity cannot exceed what the room holds");
        }
        return new SessionBookings(sessionId, instructorId, startsAt, capacity, roomMaxCapacity, false, List.of());
    }

    /** Rebuilds a stored aggregate. Meant for persistence adapters. */
    public static SessionBookings restore(
            UUID sessionId,
            UUID instructorId,
            Instant startsAt,
            int capacity,
            int roomMaxCapacity,
            boolean cancelled,
            List<Booking> bookings) {
        return new SessionBookings(sessionId, instructorId, startsAt, capacity, roomMaxCapacity, cancelled, bookings);
    }

    // --- commands --------------------------------------------------------------------

    /**
     * Books a spot for the client: confirmed if one is free, otherwise a place at the end
     * of the waiting list (R1, R2, R3).
     *
     * <p>A free spot is not given to a newcomer while people are waiting for it, so nobody
     * jumps the queue. The exception is the last stretch before the start, when the queue
     * is no longer promoted (R6) and a free spot would otherwise stay empty.
     */
    public Booking book(UUID clientId, Instant now, BookingPolicy policy) {
        requireBookable(now);
        requireNotTheInstructor(clientId);
        requireNotBooked(clientId);
        boolean spotFree = confirmedCount() < capacity;
        boolean queueHonoured = hasWaiting() && promotionOpen(now, policy);
        var status = spotFree && !queueHonoured ? BookingStatus.CONFIRMED : BookingStatus.WAITLISTED;
        var booking = new Booking(BookingId.newId(), clientId, status, nextPosition(), now);
        bookings.add(booking);
        return booking;
    }

    /**
     * An administrator puts someone in the session (R9). Unlike a client booking, it goes
     * above the session's capacity when needed, up to what the room holds, and does not wait
     * behind the queue. The session must still be ahead and not cancelled (R3).
     */
    public Booking enrol(UUID clientId, Instant now) {
        requireBookable(now);
        requireNotTheInstructor(clientId);
        requireNotBooked(clientId);
        if (confirmedCount() >= roomMaxCapacity) {
            throw new RuleViolationException("The room is full: it holds at most " + roomMaxCapacity);
        }
        var booking = new Booking(BookingId.newId(), clientId, BookingStatus.CONFIRMED, nextPosition(), now);
        bookings.add(booking);
        return booking;
    }

    /**
     * Changes how many people the session takes (R8, R11). It cannot go below the people already
     * confirmed, nor above what the room holds. A larger capacity gives the new spots to the
     * waiting list in order (R5, R6).
     *
     * @return the bookings that were promoted to confirmed
     */
    public List<Booking> changeCapacity(int newCapacity, Instant now, BookingPolicy policy) {
        if (cancelled) {
            throw new RuleViolationException("The session has been cancelled");
        }
        if (newCapacity < 1) {
            throw new RuleViolationException("Capacity must be at least 1");
        }
        if (newCapacity > roomMaxCapacity) {
            throw new RuleViolationException("Capacity cannot exceed what the room holds (" + roomMaxCapacity + ")");
        }
        if (newCapacity < confirmedCount()) {
            throw new RuleViolationException(
                    "Capacity cannot be lower than the %d people already confirmed".formatted(confirmedCount()));
        }
        capacity = newCapacity;
        return promoteWaiting(now, policy);
    }

    /**
     * Cancels a booking, or leaves the waiting list. Clients may cancel a confirmed spot
     * until the deadline (R4); an admin may always cancel. A freed spot goes to the first
     * person waiting (R5, R6).
     *
     * @return the booking that was promoted to confirmed, if any
     */
    public Optional<Booking> cancel(BookingId id, boolean byAdmin, Instant now, BookingPolicy policy) {
        var booking = find(id);
        if (!booking.status().isActive()) {
            throw new RuleViolationException("The booking is already cancelled");
        }
        if (!byAdmin && booking.status() == BookingStatus.CONFIRMED && pastDeadline(now, policy)) {
            throw new RuleViolationException(
                    "Too late to cancel: bookings can only be cancelled until %s before the start"
                            .formatted(policy.cancellationDeadline()));
        }
        replace(booking.withStatus(BookingStatus.CANCELLED));
        return promoteWaiting(now, policy).stream().findFirst();
    }

    /** The studio cancelled the session (R7): every active booking is cancelled without penalty. */
    public void cancelSession() {
        cancelled = true;
        bookings.replaceAll(b -> b.status().isActive() ? b.withStatus(BookingStatus.CANCELLED_BY_STUDIO) : b);
    }

    // --- queries ---------------------------------------------------------------------

    public UUID sessionId() {
        return sessionId;
    }

    public Instant startsAt() {
        return startsAt;
    }

    public UUID instructorId() {
        return instructorId;
    }

    public int roomMaxCapacity() {
        return roomMaxCapacity;
    }

    public int capacity() {
        return capacity;
    }

    public boolean isCancelled() {
        return cancelled;
    }

    public List<Booking> bookings() {
        return List.copyOf(bookings);
    }

    public Optional<Booking> findByClient(UUID clientId) {
        return bookings.stream().filter(b -> b.status().isActive() && b.clientId().equals(clientId)).findFirst();
    }

    public long confirmedCount() {
        return bookings.stream().filter(b -> b.status() == BookingStatus.CONFIRMED).count();
    }

    /** Who is waiting, in the order they will be served. */
    public List<Booking> waitingList() {
        return bookings.stream()
                .filter(b -> b.status() == BookingStatus.WAITLISTED)
                .sorted(Comparator.comparingInt(Booking::position))
                .toList();
    }

    // --- internals -------------------------------------------------------------------

    private void requireBookable(Instant now) {
        if (cancelled) {
            throw new RuleViolationException("The session has been cancelled");
        }
        if (!startsAt.isAfter(now)) {
            throw new RuleViolationException("The session has already started");
        }
    }

    /** Whoever leads the session does not book a place in it: they are not one of its participants. */
    private void requireNotTheInstructor(UUID clientId) {
        if (clientId.equals(instructorId)) {
            throw new RuleViolationException("The person who leads a session cannot book it");
        }
    }

    private void requireNotBooked(UUID clientId) {
        if (bookings.stream().anyMatch(b -> b.status().isActive() && b.clientId().equals(clientId))) {
            throw new AlreadyBookedException();
        }
    }

    private List<Booking> promoteWaiting(Instant now, BookingPolicy policy) {
        var promoted = new ArrayList<Booking>();
        if (!promotionOpen(now, policy)) {
            return promoted;
        }
        for (var waiting : waitingList()) {
            if (confirmedCount() >= capacity) {
                break;
            }
            var confirmed = waiting.withStatus(BookingStatus.CONFIRMED);
            replace(confirmed);
            promoted.add(confirmed);
        }
        return promoted;
    }

    private boolean promotionOpen(Instant now, BookingPolicy policy) {
        return now.isBefore(startsAt.minus(policy.promotionCutoff()));
    }

    private boolean pastDeadline(Instant now, BookingPolicy policy) {
        return now.isAfter(startsAt.minus(policy.cancellationDeadline()));
    }

    private boolean hasWaiting() {
        return bookings.stream().anyMatch(b -> b.status() == BookingStatus.WAITLISTED);
    }

    private int nextPosition() {
        return bookings.stream().mapToInt(Booking::position).max().orElse(0) + 1;
    }

    private Booking find(BookingId id) {
        return bookings.stream()
                .filter(b -> b.id().equals(id))
                .findFirst()
                .orElseThrow(() -> new RuleViolationException("The booking does not belong to this session"));
    }

    private void replace(Booking updated) {
        bookings.replaceAll(b -> b.id().equals(updated.id()) ? updated : b);
    }
}
