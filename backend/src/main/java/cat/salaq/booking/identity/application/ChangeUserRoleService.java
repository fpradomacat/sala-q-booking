package cat.salaq.booking.identity.application;

import cat.salaq.booking.identity.domain.Role;
import cat.salaq.booking.identity.domain.RuleViolationException;
import cat.salaq.booking.identity.domain.UserId;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Use case: an admin promotes or changes the role of another person. */
@Service
public class ChangeUserRoleService {

    private final UserRepository users;

    public ChangeUserRoleService(UserRepository users) {
        this.users = users;
    }

    /**
     * Admins cannot change their own role, so there is always at least one admin
     * able to undo a mistake.
     */
    @Transactional
    public void changeRole(UserId actor, UserId target, Role newRole) {
        if (actor.equals(target)) {
            throw new RuleViolationException("You cannot change your own role");
        }
        var user = users.findById(target).orElseThrow(() -> new NotFoundException("User not found"));
        users.save(user.withRole(newRole));
    }
}
