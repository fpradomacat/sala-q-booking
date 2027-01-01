package cat.salaq.booking.scheduling.application;

import cat.salaq.booking.scheduling.domain.Recurrence;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Port: what each series of sessions is (how it repeats, and whether it never ends). */
public interface SeriesRegistry {

    record Info(UUID id, Recurrence.Kind kind, boolean openEnded, Instant firstStartsAt) {}

    void register(Info series);

    Optional<Info> find(UUID id);

    List<Info> openEnded();
}
