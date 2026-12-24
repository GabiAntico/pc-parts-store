package io.github.gabiantico.pcpartsstore.shared.web;

import io.github.gabiantico.pcpartsstore.shared.application.InvalidRequestException;
import io.github.gabiantico.pcpartsstore.shared.application.NotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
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
        var problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, exception.getMessage());
        problem.setTitle("Not Found");
        problem.setProperty("code", exception.code());
        return problem;
    }

    @ExceptionHandler(InvalidRequestException.class)
    ProblemDetail invalid(InvalidRequestException exception) {
        var problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, exception.getMessage());
        problem.setTitle("Bad Request");
        problem.setProperty("code", exception.code());
        return problem;
    }
}
