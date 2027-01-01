package cat.salaq.booking.identity.infrastructure.web;

import cat.salaq.booking.identity.application.RegisterUserCommand;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** JSON body of POST /api/auth/register. Size limits keep absurd payloads out early. */
record RegisterRequest(
        @NotNull @Size(max = 254) String email,
        @NotNull @Size(max = 100) String firstName,
        @NotNull @Size(max = 100) String lastName,
        @NotNull @Size(max = 30) String phone,
        @NotNull @Size(max = 256) String password,
        boolean acceptsPrivacyPolicy,
        @jakarta.validation.constraints.Pattern(regexp = "ca|es") String language) {

    RegisterUserCommand toCommand() {
        return new RegisterUserCommand(email, firstName, lastName, phone, password, acceptsPrivacyPolicy, language);
    }
}
