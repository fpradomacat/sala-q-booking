package cat.salaq.booking.identity.application;

import cat.salaq.booking.identity.UserDirectory;
import cat.salaq.booking.identity.UserSummary;
import cat.salaq.booking.identity.domain.Role;
import cat.salaq.booking.identity.domain.UserId;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
class UserDirectoryService implements UserDirectory {

    private final UserRepository users;
    private final UserPhotos photos;

    UserDirectoryService(UserRepository users, UserPhotos photos) {
        this.users = users;
        this.photos = photos;
    }

    @Override
    public List<UserSummary> summaries(Collection<UUID> userIds) {
        var versions = photos.versions(userIds);
        return userIds.stream()
                .distinct()
                .map(id -> users.findById(new UserId(id)))
                .flatMap(Optional::stream)
                .map(user -> new UserSummary(user.id().value(), user.displayName(), user.email().value(), versions.get(user.id().value()), user.firstName(), user.language()))
                .toList();
    }

    @Override
    public List<UserSummary> administrators() {
        return users.search(null, cat.salaq.booking.identity.domain.Role.ADMIN, 100).stream()
                .map(user -> new UserSummary(user.id().value(), user.displayName(), user.email().value(), null, user.firstName(), user.language()))
                .toList();
    }

    @Override
    public boolean isEmailVerified(UUID userId) {
        return users.findById(new UserId(userId)).map(user -> user.emailVerified()).orElse(false);
    }

    @Override
    public boolean canLeadSessions(UUID userId) {
        return users.findById(new UserId(userId))
                .map(user -> user.role() == Role.INSTRUCTOR || user.role() == Role.ADMIN)
                .orElse(false);
    }
}
