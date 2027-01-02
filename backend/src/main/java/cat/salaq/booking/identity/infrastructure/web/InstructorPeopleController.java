package cat.salaq.booking.identity.infrastructure.web;

import cat.salaq.booking.identity.application.ListUsersService;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Lets an instructor find somebody to put in a session they lead. Restricted to instructors in
 * SecurityConfig. It gives names only (no e-mail, phone or role) and needs a few letters typed,
 * so it cannot be used to list everybody.
 */
@RestController
@RequestMapping("/api/instructor/people")
class InstructorPeopleController {

    private static final int MIN_LETTERS = 2;
    private static final int MAX_RESULTS = 10;

    record Person(UUID id, String displayName) {}

    private final ListUsersService listUsers;

    InstructorPeopleController(ListUsersService listUsers) {
        this.listUsers = listUsers;
    }

    @GetMapping
    List<Person> search(@RequestParam(name = "q", defaultValue = "") String text) {
        if (text.strip().length() < MIN_LETTERS) {
            return List.of();
        }
        return listUsers.list(null, text.strip(), MAX_RESULTS).stream()
                .map(user -> new Person(user.id(), user.displayName()))
                .toList();
    }
}
