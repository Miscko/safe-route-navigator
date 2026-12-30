package io.github.Miscko.safe_route_navigator.saferoute.api.exception;

import io.github.Miscko.safe_route_navigator.saferoute.application.exception.ExternalServiceException;
import io.github.Miscko.safe_route_navigator.saferoute.application.exception.RouteForecastException;
import io.github.Miscko.safe_route_navigator.saferoute.application.exception.RouteLimitExceededException;
import io.github.Miscko.safe_route_navigator.saferoute.application.exception.RouteNotFoundException;
import io.github.Miscko.safe_route_navigator.saferoute.application.exception.RouteHistoryNotFoundException;
import jakarta.validation.ConstraintViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.dao.DataAccessException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.net.URI;
import java.util.List;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler({MethodArgumentNotValidException.class, HttpMessageNotReadableException.class,
            ConstraintViolationException.class, HandlerMethodValidationException.class,
            IllegalArgumentException.class, MissingServletRequestParameterException.class,
            MethodArgumentTypeMismatchException.class})
    ProblemDetail handleBadRequest(Exception exception) {
        ProblemDetail problem = problem(HttpStatus.BAD_REQUEST,
                "Invalid request", "The request body or one of its values is invalid.");
        if (exception instanceof MethodArgumentNotValidException validationException) {
            List<String> fields = validationException.getBindingResult().getFieldErrors().stream()
                    .map(this::fieldError)
                    .distinct()
                    .toList();
            problem.setProperty("invalidFields", fields);
        }
        return problem;
    }

    @ExceptionHandler(RouteNotFoundException.class)
    ProblemDetail handleRouteNotFound() {
        return problem(HttpStatus.NOT_FOUND, "Route not found",
                "No route was found for the supplied coordinates.");
    }

    @ExceptionHandler(RouteHistoryNotFoundException.class)
    ProblemDetail handleRouteHistoryNotFound() {
        return problem(HttpStatus.NOT_FOUND, "Route history not found",
                "The requested saved route was not found.");
    }

    @ExceptionHandler(DataAccessException.class)
    ProblemDetail handlePersistenceFailure() {
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "Route history operation failed",
                "The persistence operation could not be completed.");
    }

    @ExceptionHandler({RouteLimitExceededException.class, RouteForecastException.class})
    ProblemDetail handleUnprocessableRequest() {
        return problem(HttpStatus.UNPROCESSABLE_ENTITY, "Forecast cannot be completed",
                "The route forecast could not be completed for this request.");
    }

    @ExceptionHandler(ExternalServiceException.class)
    ProblemDetail handleExternalService(ExternalServiceException exception) {
        return switch (exception.kind()) {
            case INVALID_RESPONSE -> problem(HttpStatus.BAD_GATEWAY, "External service error",
                    "An external service returned an invalid response.");
            case UNAVAILABLE -> problem(HttpStatus.SERVICE_UNAVAILABLE, "External service unavailable",
                    "A required external service is temporarily unavailable.");
            case TIMEOUT -> problem(HttpStatus.GATEWAY_TIMEOUT, "External service timeout",
                    "A required external service did not respond in time.");
        };
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail handleUnexpected(Exception exception) {
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "Internal server error",
                "An unexpected internal error occurred.");
    }

    private ProblemDetail problem(HttpStatus status, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setType(URI.create("about:blank"));
        return problem;
    }

    private String fieldError(FieldError error) {
        return error.getField() + ": " + error.getDefaultMessage();
    }
}
