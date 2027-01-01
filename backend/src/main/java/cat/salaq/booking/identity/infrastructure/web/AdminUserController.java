package cat.salaq.booking.identity.infrastructure.web;

import cat.salaq.booking.identity.application.ChangeUserRoleService;
import cat.salaq.booking.identity.application.CreateUserByAdminService;
import cat.salaq.booking.identity.application.ListUsersService;
import cat.salaq.booking.identity.application.UserProfile;
import cat.salaq.booking.identity.domain.Role;
import cat.salaq.booking.identity.domain.UserId;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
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

    record CreateUserRequest(
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(max = 100) String firstName,
            @NotBlank @Size(max = 100) String lastName,
            @NotBlank @Size(max = 30) String phone,
            @NotBlank @Size(max = 200) String password,
            @NotNull Role role) {}

    record IdResponse(UUID id) {}

    private final CreateUserByAdminService createUser;
    private final ListUsersService listUsers;
    private final ChangeUserRoleService changeUserRole;

    AdminUserController(
            ListUsersService listUsers, ChangeUserRoleService changeUserRole, CreateUserByAdminService createUser) {
        this.createUser = createUser;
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

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    IdResponse create(@Valid @RequestBody CreateUserRequest request) {
        return new IdResponse(
                createUser.create(request.email(), request.firstName(), request.lastName(), request.phone(), request.password(), request.role()).value());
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
