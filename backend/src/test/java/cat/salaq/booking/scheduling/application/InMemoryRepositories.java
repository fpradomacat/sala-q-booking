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
        public Optional<Session> findLastInSeries(java.util.UUID seriesId) {
            return stored.values().stream()
                    .filter(s -> seriesId.equals(s.seriesId()))
                    .max(Comparator.comparing(Session::startsAt));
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
        public Paged<Session> findUpcoming(
                Instant from,
                java.util.UUID instructorId,
                java.util.Collection<cat.salaq.booking.scheduling.domain.ActivityId> activityIds,
                int page,
                int size) {
            var all = stored.values().stream()
                    .filter(s -> s.status() == cat.salaq.booking.scheduling.domain.SessionStatus.SCHEDULED)
                    .filter(s -> !s.startsAt().isBefore(from))
                    .filter(s -> instructorId == null || instructorId.equals(s.instructorId()))
                    .filter(s -> activityIds == null || activityIds.contains(s.activityId()))
                    .sorted(Comparator.comparing(Session::startsAt))
                    .toList();
            return new Paged<>(all.stream().skip((long) page * size).limit(size).toList(), page, size, all.size());
        }

        @Override
        public List<Session> findStartingBetween(Instant from, Instant to) {
            return stored.values().stream()
                    .filter(s -> !s.startsAt().isBefore(from) && s.startsAt().isBefore(to))
                    .sorted(Comparator.comparing(Session::startsAt))
                    .toList();
        }
    }

    static class Series implements SeriesRegistry {
        final Map<java.util.UUID, Info> stored = new HashMap<>();

        @Override
        public void register(Info series) {
            stored.put(series.id(), series);
        }

        @Override
        public Optional<Info> find(java.util.UUID id) {
            return Optional.ofNullable(stored.get(id));
        }

        @Override
        public List<Info> openEnded() {
            return stored.values().stream().filter(Info::openEnded).toList();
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
        public List<Activity> findByOwner(java.util.UUID ownerId) {
            return findAll().stream().filter(a -> a.ownerId().equals(ownerId)).toList();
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
        final Map<ActivityId, Stored> stored = new HashMap<>();

        @Override
        public void save(ActivityId activityId, byte[] bytes, String contentType, Instant now) {
            stored.put(activityId, new Stored(bytes, contentType, now.toEpochMilli()));
        }

        @Override
        public Optional<Stored> find(ActivityId activityId) {
            return Optional.ofNullable(stored.get(activityId));
        }

        @Override
        public void delete(ActivityId activityId) {
            stored.remove(activityId);
        }

        @Override
        public Map<ActivityId, Long> versionsOf(java.util.Collection<ActivityId> activityIds) {
            var result = new HashMap<ActivityId, Long>();
            activityIds.stream().filter(stored::containsKey).forEach(id -> result.put(id, stored.get(id).version()));
            return result;
        }
    }

    /** The service over an in-memory store, with a fixed clock. */
    static ActivityPhotoService photoService(Photos photos, Activities activities) {
        var clock = java.time.Clock.fixed(Instant.parse("2027-01-10T10:00:00Z"), java.time.ZoneOffset.UTC);
        return new ActivityPhotoService(photos, activities, new cat.salaq.booking.media.UploadLimiter(clock), clock);
    }
}
