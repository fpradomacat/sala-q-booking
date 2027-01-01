package cat.salaq.booking.scheduling.infrastructure.web;

import cat.salaq.booking.scheduling.CapacityChangeRejected;
import cat.salaq.booking.scheduling.application.ForbiddenException;
import cat.salaq.booking.scheduling.application.SchedulingConflictException;
import cat.salaq.booking.scheduling.application.NotFoundException;
import cat.salaq.booking.scheduling.domain.RuleViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/** Translates scheduling errors to RFC 9457 problem details. */
@RestControllerAdvice(basePackages = "cat.salaq.booking.scheduling")
class SchedulingExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(RuleViolationException.class)
    ProblemDetail onRuleViolation(RuleViolationException e) {
        var problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_ENTITY, e.getMessage());
        problem.setTitle("Business rule violated");
        return problem;
    }

    @ExceptionHandler(CapacityChangeRejected.class)
    ProblemDetail onCapacityRejected(CapacityChangeRejected e) {
        var problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_ENTITY, e.getMessage());
        problem.setTitle("Business rule violated");
        return problem;
    }

    @ExceptionHandler(SchedulingConflictException.class)
    ProblemDetail onConflict(SchedulingConflictException e) {
        var problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
        problem.setTitle("Scheduling conflict");
        problem.setProperty(
                "conflicts",
                e.conflicts().stream()
                        .map(c -> java.util.Map.of("startsAt", c.startsAt().toString(), "cause", c.cause().name()))
                        .toList());
        return problem;
    }

    @ExceptionHandler(cat.salaq.booking.media.InvalidImageException.class)
    ProblemDetail onInvalidImage(cat.salaq.booking.media.InvalidImageException e) {
        var problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_ENTITY, e.getMessage());
        problem.setTitle("Invalid picture");
        return problem;
    }

    @ExceptionHandler(cat.salaq.booking.media.TooManyUploadsException.class)
    org.springframework.http.ResponseEntity<ProblemDetail> onTooManyUploads(cat.salaq.booking.media.TooManyUploadsException e) {
        var problem = ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS, e.getMessage());
        problem.setTitle("Too many uploads");
        return org.springframework.http.ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header("Retry-After", String.valueOf(e.retryAfterSeconds()))
                .body(problem);
    }

    @ExceptionHandler(ForbiddenException.class)
    ProblemDetail onForbidden(ForbiddenException e) {
        var problem = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, e.getMessage());
        problem.setTitle("Forbidden");
        return problem;
    }

    @ExceptionHandler(NotFoundException.class)
    ProblemDetail onNotFound(NotFoundException e) {
        var problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
        problem.setTitle("Not found");
        return problem;
    }
}
