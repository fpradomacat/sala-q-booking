package cat.salaq.booking.identity.application;

import cat.salaq.booking.identity.domain.UserId;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Use case: show the signed-in user their own profile. */
@Service
@Transactional(readOnly = true)
public class CurrentUserService {

    private final UserRepository users;
    private final UserPhotos photos;

    public CurrentUserService(UserRepository users, UserPhotos photos) {
        this.users = users;
        this.photos = photos;
    }

    public UserProfile profileOf(UserId id) {
        return users.findById(id)
                .map(
                        user ->
                                new UserProfile(
                                        user.id().value(),
                                        user.email().value(),
                                        user.firstName(),
                                        user.lastName(),
                                        user.displayName(),
                                        user.phone(),
                                        user.role(),
                                        user.emailVerified(),
                                        photos.versions(java.util.List.of(user.id().value())).get(user.id().value()),
                                        user.language()))
                .orElseThrow(() -> new NotFoundException("User not found"));
    }
}
