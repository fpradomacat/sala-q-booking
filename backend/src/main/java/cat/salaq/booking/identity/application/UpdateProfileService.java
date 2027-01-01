package cat.salaq.booking.identity.application;

import cat.salaq.booking.identity.domain.UserId;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Use case: a signed-in person corrects their own name and phone. The e-mail stays as it is. */
@Service
public class UpdateProfileService {

    private final UserRepository users;

    public UpdateProfileService(UserRepository users) {
        this.users = users;
    }

    @Transactional
    public UserProfile update(UserId id, String firstName, String lastName, String phone) {
        var user = users.findById(id).orElseThrow(() -> new NotFoundException("User not found"));
        var updated = user.withDetails(firstName, lastName, phone);
        users.save(updated);
        return new UserProfile(
                updated.id().value(),
                updated.email().value(),
                updated.firstName(),
                updated.lastName(),
                updated.displayName(),
                updated.phone(),
                updated.role(),
                updated.emailVerified());
    }
}
