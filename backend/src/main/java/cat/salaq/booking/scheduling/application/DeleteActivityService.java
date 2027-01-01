package cat.salaq.booking.scheduling.application;

import cat.salaq.booking.scheduling.domain.ActivityId;
import cat.salaq.booking.scheduling.domain.RuleViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Use case: remove an activity nobody has ever scheduled. History is never rewritten. */
@Service
public class DeleteActivityService {

    private final ActivityRepository activities;
    private final SessionRepository sessions;

    public DeleteActivityService(ActivityRepository activities, SessionRepository sessions) {
        this.activities = activities;
        this.sessions = sessions;
    }

    @Transactional
    public void delete(ActivityId id) {
        activities.findById(id).orElseThrow(() -> new NotFoundException("Unknown activity"));
        if (sessions.existsForActivity(id)) {
            throw new RuleViolationException("The activity has sessions and cannot be deleted");
        }
        activities.delete(id);
    }
}
