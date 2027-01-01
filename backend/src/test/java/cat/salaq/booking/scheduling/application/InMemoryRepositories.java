package cat.salaq.booking.scheduling.application;

import cat.salaq.booking.scheduling.domain.Activity;
import cat.salaq.booking.scheduling.domain.ActivityId;
import cat.salaq.booking.scheduling.domain.Room;
import cat.salaq.booking.scheduling.domain.RoomId;
import cat.salaq.booking.scheduling.domain.Session;
import cat.salaq.booking.scheduling.domain.SessionId;
import java.time.Instant;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** In-memory fakes of the ports, so use cases are tested without Spring or a database. */
final class InMemoryRepositories {

    private InMemoryRepositories() {}

    static class Sessions implements SessionRepository {
        final Map<SessionId, Session> stored = new HashMap<>();

        @Override
        public void save(Session session) {
            stored.put(session.id(), session);
        }

        @Override
        public void saveAll(java.util.Collection<Session> sessions) {
            sessions.forEach(this::save);
        }

        @Override
        public List<Session> findLiveOverlapping(
                cat.salaq.booking.scheduling.domain.RoomId room, java.util.UUID instructorId, Instant from, Instant to) {
            return stored.values().stream()
                    .filter(s -> s.status().holdsItsSlot())
                    .filter(s -> s.startsAt().isBefore(to) && s.endsAt().isAfter(from))
                    .filter(s -> s.roomId().equals(room) || s.instructorId().equals(instructorId))
                    .sorted(Comparator.comparing(Session::startsAt))
                    .toList();
        }

        @Override
        public List<Session> findLiveInSeriesFrom(java.util.UUID seriesId, Instant from) {
            return stored.values().stream()
                    .filter(s -> seriesId.equals(s.seriesId()) && !s.startsAt().isBefore(from))
                    .filter(s -> s.status().holdsItsSlot())
                    .sorted(Comparator.comparing(Session::startsAt))
                    .toList();
        }

        @Override
        public List<Session> findByStatus(cat.salaq.booking.scheduling.domain.SessionStatus status, Instant from) {
            return stored.values().stream()
                    .filter(s -> s.status() == status && !s.startsAt().isBefore(from))
                    .sorted(Comparator.comparing(Session::startsAt))
                    .toList();
        }

        @Override
        public List<Session> findProposedBy(java.util.UUID instructorId, Instant from) {
            return stored.values().stream()
                    .filter(s -> instructorId.equals(s.proposedBy()) && !s.startsAt().isBefore(from))
                    .filter(s -> s.status() == cat.salaq.booking.scheduling.domain.SessionStatus.PENDING_APPROVAL
                            || s.status() == cat.salaq.booking.scheduling.domain.SessionStatus.REJECTED)
                    .sorted(Comparator.comparing(Session::startsAt))
                    .toList();
        }

        @Override
        public List<Session> findPendingInSeries(java.util.UUID seriesId) {
            return stored.values().stream()
                    .filter(s -> seriesId.equals(s.seriesId()) && s.status() == cat.salaq.booking.scheduling.domain.SessionStatus.PENDING_APPROVAL)
                    .sorted(Comparator.comparing(Session::startsAt))
                    .toList();
        }

        @Override
        public Optional<Session> findById(SessionId id) {
            return Optional.ofNullable(stored.get(id));
        }

        @Override
        public boolean existsForActivity(ActivityId activityId) {
            return stored.values().stream().anyMatch(s -> s.activityId().equals(activityId));
        }

        @Override
        public List<Session> findStartingBetween(Instant from, Instant to) {
            return stored.values().stream()
                    .filter(s -> !s.startsAt().isBefore(from) && s.startsAt().isBefore(to))
                    .sorted(Comparator.comparing(Session::startsAt))
                    .toList();
        }
    }

    static class Activities implements ActivityRepository {
        final Map<ActivityId, Activity> stored = new HashMap<>();

        @Override
        public void save(Activity activity) {
            stored.put(activity.id(), activity);
        }

        @Override
        public void delete(ActivityId id) {
            stored.remove(id);
        }

        @Override
        public Optional<Activity> findById(ActivityId id) {
            return Optional.ofNullable(stored.get(id));
        }

        @Override
        public List<Activity> findAll() {
            return stored.values().stream().sorted(Comparator.comparing(Activity::name)).toList();
        }

        @Override
        public List<Activity> findAllById(Collection<ActivityId> ids) {
            return ids.stream().map(stored::get).filter(java.util.Objects::nonNull).toList();
        }
    }

    static class Rooms implements RoomRepository {
        final Map<RoomId, Room> stored = new HashMap<>();

        @Override
        public Optional<Room> findById(RoomId id) {
            return Optional.ofNullable(stored.get(id));
        }

        @Override
        public List<Room> findAll() {
            return List.copyOf(stored.values());
        }
    }

    static class Photos implements ActivityPhotos {
        final Map<List<Object>, Stored> stored = new HashMap<>();

        private static List<Object> key(ActivityId activityId, java.util.UUID owner) {
            return List.of(activityId, owner);
        }

        @Override
        public void save(ActivityId activityId, java.util.UUID ownerId, byte[] bytes, String contentType, Instant now) {
            stored.put(key(activityId, ownerId), new Stored(bytes, contentType, now.toEpochMilli()));
        }

        @Override
        public Optional<Stored> find(ActivityId activityId, java.util.UUID ownerId) {
            return Optional.ofNullable(stored.get(key(activityId, ownerId)));
        }

        @Override
        public void delete(ActivityId activityId, java.util.UUID ownerId) {
            stored.remove(key(activityId, ownerId));
        }

        @Override
        public List<Entry> entriesOf(java.util.Collection<ActivityId> activityIds) {
            return entries(e -> activityIds.contains(e.activityId()));
        }

        @Override
        public List<Entry> entriesOwnedBy(java.util.UUID ownerId) {
            return entries(e -> e.ownerId().equals(ownerId));
        }

        private List<Entry> entries(java.util.function.Predicate<Entry> filter) {
            return stored.entrySet().stream()
                    .map(e -> new Entry((ActivityId) e.getKey().get(0), (java.util.UUID) e.getKey().get(1), e.getValue().version()))
                    .filter(filter)
                    .toList();
        }
    }

    /** The service over an in-memory store, with a fixed clock. */
    static ActivityPhotoService photoService(Photos photos, Activities activities) {
        var clock = java.time.Clock.fixed(Instant.parse("2027-01-10T10:00:00Z"), java.time.ZoneOffset.UTC);
        return new ActivityPhotoService(photos, activities, new cat.salaq.booking.media.UploadLimiter(clock), clock);
    }
}
