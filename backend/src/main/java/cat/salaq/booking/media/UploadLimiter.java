package cat.salaq.booking.media;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/** Stops one person from uploading pictures over and over (profile and activity photos together): {@value #MAX_UPLOADS} per hour. */
@Component
public class UploadLimiter {

    public static final int MAX_UPLOADS = 10;
    static final Duration WINDOW = Duration.ofHours(1);

    private final Clock clock;
    private final Map<UUID, ArrayDeque<Long>> uploads = new ConcurrentHashMap<>();

    public UploadLimiter(Clock clock) {
        this.clock = clock;
    }

    /** Counts this upload, or refuses it when the person has used up the hour. */
    public void checkAllowed(UUID userId) {
        var now = clock.millis();
        var times = uploads.computeIfAbsent(userId, id -> new ArrayDeque<>());
        synchronized (times) {
            while (!times.isEmpty() && now - times.peekFirst() >= WINDOW.toMillis()) {
                times.pollFirst();
            }
            if (times.size() >= MAX_UPLOADS) {
                throw new TooManyUploadsException((WINDOW.toMillis() - (now - times.peekFirst())) / 1000);
            }
            times.addLast(now);
        }
    }
}
