package cat.salaq.booking.identity.infrastructure.web;

import cat.salaq.booking.identity.application.EmailAlreadyRegisteredException;
import cat.salaq.booking.identity.application.InvalidCredentialsException;
import cat.salaq.booking.identity.application.InvalidVerificationTokenException;
import cat.salaq.booking.identity.application.TooManyAttemptsException;
import org.springframework.http.ResponseEntity;
import cat.salaq.booking.identity.application.NotFoundException;
import cat.salaq.booking.identity.domain.RuleViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/** Translates identity errors to RFC 9457 problem details. */
@RestControllerAdvice(basePackages = "cat.salaq.booking.identity")
class IdentityExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(RuleViolationException.class)
    ProblemDetail onRuleViolation(RuleViolationException e) {
        return problem(HttpStatus.UNPROCESSABLE_ENTITY, "Business rule violated", e.getMessage());
    }

    @ExceptionHandler(EmailAlreadyRegisteredException.class)
    ProblemDetail onDuplicateEmail(EmailAlreadyRegisteredException e) {
        return problem(HttpStatus.CONFLICT, "E-mail already registered", e.getMessage());
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    ProblemDetail onInvalidCredentials(InvalidCredentialsException e) {
        return problem(HttpStatus.UNAUTHORIZED, "Invalid credentials", e.getMessage());
    }

    @ExceptionHandler(cat.salaq.booking.identity.application.InvalidRefreshTokenException.class)
    ResponseEntity<ProblemDetail> onInvalidRefresh(cat.salaq.booking.identity.application.InvalidRefreshTokenException e) {
        // Tell the browser to drop the cookie, so it does not keep sending a dead one.
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .header(org.springframework.http.HttpHeaders.SET_COOKIE, AuthController.clearedRefreshCookie().toString())
                .body(problem(HttpStatus.UNAUTHORIZED, "Session expired", e.getMessage()));
    }

    @ExceptionHandler(InvalidVerificationTokenException.class)
    ProblemDetail onInvalidToken(InvalidVerificationTokenException e) {
        return problem(HttpStatus.BAD_REQUEST, "Invalid verification link", e.getMessage());
    }

    @ExceptionHandler(TooManyAttemptsException.class)
    ResponseEntity<ProblemDetail> onTooMany(TooManyAttemptsException e) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header("Retry-After", String.valueOf(e.retryAfterSeconds()))
                .body(problem(HttpStatus.TOO_MANY_REQUESTS, "Too many attempts", e.getMessage()));
    }

    @ExceptionHandler(cat.salaq.booking.media.InvalidImageException.class)
    ProblemDetail onInvalidImage(cat.salaq.booking.media.InvalidImageException e) {
        return problem(HttpStatus.UNPROCESSABLE_ENTITY, "Invalid picture", e.getMessage());
    }

    @ExceptionHandler(cat.salaq.booking.media.TooManyUploadsException.class)
    ResponseEntity<ProblemDetail> onTooManyUploads(cat.salaq.booking.media.TooManyUploadsException e) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header("Retry-After", String.valueOf(e.retryAfterSeconds()))
                .body(problem(HttpStatus.TOO_MANY_REQUESTS, "Too many uploads", e.getMessage()));
    }

    @ExceptionHandler(NotFoundException.class)
    ProblemDetail onNotFound(NotFoundException e) {
        return problem(HttpStatus.NOT_FOUND, "Not found", e.getMessage());
    }

    private static ProblemDetail problem(HttpStatus status, String title, String detail) {
        var problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        return problem;
    }
}
