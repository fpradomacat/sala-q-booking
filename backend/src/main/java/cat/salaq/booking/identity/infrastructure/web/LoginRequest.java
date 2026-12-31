package cat.salaq.booking.identity.infrastructure.web;

import cat.salaq.booking.identity.application.LoginCommand;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

record LoginRequest(@NotNull @Size(max = 254) String email, @NotNull @Size(max = 256) String password) {

    LoginCommand toCommand() {
        return new LoginCommand(email, password);
    }
}
