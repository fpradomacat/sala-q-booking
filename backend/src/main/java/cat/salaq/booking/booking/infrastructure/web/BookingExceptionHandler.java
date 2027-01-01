package cat.salaq.booking.booking.infrastructure.web;

import cat.salaq.booking.booking.application.ConcurrentBookingUpdateException;
import cat.salaq.booking.booking.application.EmailNotVerifiedException;
import cat.salaq.booking.booking.application.ForbiddenException;
import cat.salaq.booking.booking.application.NotFoundException;
import cat.salaq.booking.booking.domain.AlreadyBookedException;
import cat.salaq.booking.booking.domain.RuleViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Translates booking errors to RFC 9457 problem details. */
@RestControllerAdvice(basePackages = "cat.salaq.booking.booking")
class BookingExceptionHandler {

    @ExceptionHandler(AlreadyBookedException.class)
    ProblemDetail onAlreadyBooked(AlreadyBookedException e) {
        return problem(HttpStatus.CONFLICT, "Already booked", e.getMessage());
    }

    @ExceptionHandler(RuleViolationException.class)
    ProblemDetail onRuleViolation(RuleViolationException e) {
        return problem(HttpStatus.UNPROCESSABLE_ENTITY, "Business rule violated", e.getMessage());
    }

    @ExceptionHandler(ForbiddenException.class)
    ProblemDetail onForbidden(ForbiddenException e) {
        return problem(HttpStatus.FORBIDDEN, "Forbidden", e.getMessage());
    }

    @ExceptionHandler(EmailNotVerifiedException.class)
    ProblemDetail onEmailNotVerified(EmailNotVerifiedException e) {
        var problem = problem(HttpStatus.FORBIDDEN, "E-mail not verified", e.getMessage());
        problem.setProperty("code", "EMAIL_NOT_VERIFIED"); // the UI shows a specific message
        return problem;
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail onBadRequest(IllegalArgumentException e) {
        return problem(HttpStatus.BAD_REQUEST, "Bad request", e.getMessage());
    }

    @ExceptionHandler(NotFoundException.class)
    ProblemDetail onNotFound(NotFoundException e) {
        return problem(HttpStatus.NOT_FOUND, "Not found", e.getMessage());
    }

    @ExceptionHandler(ConcurrentBookingUpdateException.class)
    ProblemDetail onConflict(ConcurrentBookingUpdateException e) {
        return problem(HttpStatus.CONFLICT, "Busy", "The session is very busy right now, please try again");
    }

    private static ProblemDetail problem(HttpStatus status, String title, String detail) {
        var problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        return problem;
    }
}
