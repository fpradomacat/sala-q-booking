package cat.salaq.booking.identity.infrastructure.web;

import cat.salaq.booking.identity.application.ChangeUserRoleService;
import cat.salaq.booking.identity.application.ListUsersService;
import cat.salaq.booking.identity.application.UserProfile;
import cat.salaq.booking.identity.domain.Role;
import cat.salaq.booking.identity.domain.UserId;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Administration of people and roles. Restricted to admins in SecurityConfig. */
@RestController
@RequestMapping("/api/admin/users")
class AdminUserController {

    record ChangeRoleRequest(@NotNull Role role) {}

    private final ListUsersService listUsers;
    private final ChangeUserRoleService changeUserRole;

    AdminUserController(ListUsersService listUsers, ChangeUserRoleService changeUserRole) {
        this.listUsers = listUsers;
        this.changeUserRole = changeUserRole;
    }

    @GetMapping
    List<UserProfile> list(
            @RequestParam(required = false) Role role,
            @RequestParam(name = "q", defaultValue = "") String text,
            @RequestParam(defaultValue = "20") int limit) {
        return listUsers.list(role, text, limit);
    }

    @PutMapping("/{id}/role")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void changeRole(
            @PathVariable UUID id,
            @Valid @RequestBody ChangeRoleRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        changeUserRole.changeRole(new UserId(UUID.fromString(jwt.getSubject())), new UserId(id), request.role());
    }
}
