package cat.salaq.booking.identity.application;

import cat.salaq.booking.identity.domain.User;
import cat.salaq.booking.identity.domain.UserId;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Use case: a signed-in person corrects their own name and phone. The e-mail stays as it is. */
@Service
public class UpdateProfileService {

    private final UserRepository users;
    private final UserPhotos photos;

    public UpdateProfileService(UserRepository users, UserPhotos photos) {
        this.users = users;
        this.photos = photos;
    }

    @Transactional
    public UserProfile update(UserId id, String firstName, String lastName, String phone) {
        var user = users.findById(id).orElseThrow(() -> new NotFoundException("User not found"));
        return save(user.withDetails(firstName, lastName, phone));
    }

    /** The language of the app for this person, and of the e-mails we send them. */
    @Transactional
    public UserProfile changeLanguage(UserId id, String language) {
        var user = users.findById(id).orElseThrow(() -> new NotFoundException("User not found"));
        return save(user.withLanguage(language));
    }

    private UserProfile save(User updated) {
        users.save(updated);
        return new UserProfile(
                updated.id().value(),
                updated.email().value(),
                updated.firstName(),
                updated.lastName(),
                updated.displayName(),
                updated.phone(),
                updated.role(),
                updated.emailVerified(),
                photos.versions(java.util.List.of(updated.id().value())).get(updated.id().value()),
                updated.language());
    }
}
