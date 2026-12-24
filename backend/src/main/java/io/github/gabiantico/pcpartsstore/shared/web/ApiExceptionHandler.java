package io.github.gabiantico.pcpartsstore.shared.web;

import io.github.gabiantico.pcpartsstore.shared.application.ConflictException;
import io.github.gabiantico.pcpartsstore.shared.application.ForbiddenException;
import io.github.gabiantico.pcpartsstore.shared.application.InvalidRequestException;
import io.github.gabiantico.pcpartsstore.shared.application.NotFoundException;
import io.github.gabiantico.pcpartsstore.shared.application.TooManyRequestsException;
import io.github.gabiantico.pcpartsstore.shared.application.UnauthorizedException;
import io.github.gabiantico.pcpartsstore.shared.application.UnavailableException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * The store's own errors as problem details, with a stable {@code code} a client can act on (D-013). Spring's
 * errors (validation, unknown paths) keep its own problem details.
 */
@RestControllerAdvice
class ApiExceptionHandler {

    @ExceptionHandler(NotFoundException.class)
    ProblemDetail notFound(NotFoundException exception) {
        return problem(HttpStatus.NOT_FOUND, "Not Found", exception.code(), exception.getMessage());
    }

    @ExceptionHandler(InvalidRequestException.class)
    ProblemDetail invalid(InvalidRequestException exception) {
        return problem(HttpStatus.BAD_REQUEST, "Bad Request", exception.code(), exception.getMessage());
    }

    @ExceptionHandler(ConflictException.class)
    ProblemDetail conflict(ConflictException exception) {
        return problem(HttpStatus.CONFLICT, "Conflict", exception.code(), exception.getMessage());
    }

    @ExceptionHandler(UnauthorizedException.class)
    ProblemDetail unauthorized(UnauthorizedException exception) {
        return problem(HttpStatus.UNAUTHORIZED, "Unauthorized", exception.code(), exception.getMessage());
    }

    @ExceptionHandler(ForbiddenException.class)
    ProblemDetail forbidden(ForbiddenException exception) {
        return problem(HttpStatus.FORBIDDEN, "Forbidden", exception.code(), exception.getMessage());
    }

    @ExceptionHandler(TooManyRequestsException.class)
    ResponseEntity<ProblemDetail> tooMany(TooManyRequestsException exception) {
        var problem =
                problem(HttpStatus.TOO_MANY_REQUESTS, "Too Many Requests", exception.code(), exception.getMessage());
        // Rounded up: a client that waits as long as it says is let through.
        var seconds = exception.retryAfter().plusMillis(999).toSeconds();
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, Long.toString(seconds))
                .body(problem);
    }

    @ExceptionHandler(UnavailableException.class)
    ProblemDetail unavailable(UnavailableException exception) {
        return problem(HttpStatus.SERVICE_UNAVAILABLE, "Service Unavailable", exception.code(), exception.getMessage());
    }

    private static ProblemDetail problem(HttpStatus status, String title, String code, String detail) {
        var problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setProperty("code", code);
        return problem;
    }
}
