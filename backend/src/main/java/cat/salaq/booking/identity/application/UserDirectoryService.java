package cat.salaq.booking.identity.application;

import cat.salaq.booking.identity.UserDirectory;
import cat.salaq.booking.identity.domain.Role;
import cat.salaq.booking.identity.domain.UserId;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
class UserDirectoryService implements UserDirectory {

    private final UserRepository users;

    UserDirectoryService(UserRepository users) {
        this.users = users;
    }

    @Override
    public boolean canLeadSessions(UUID userId) {
        return users.findById(new UserId(userId))
                .map(user -> user.role() == Role.INSTRUCTOR || user.role() == Role.ADMIN)
                .orElse(false);
    }
}
