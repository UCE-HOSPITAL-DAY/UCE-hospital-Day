package ec.edu.uce.hospitaldia.catalog.infrastructure.web;

import ec.edu.uce.hospitaldia.catalog.application.ClosedDayAlreadyExistsException;
import ec.edu.uce.hospitaldia.catalog.domain.ClosedDayNotAllowedException;
import ec.edu.uce.hospitaldia.catalog.domain.InvalidCatalogDataException;
import ec.edu.uce.hospitaldia.shared.web.ApiErrorResponse;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Maps the closed-day administration errors to the common ApiErrorResponse body. It runs before
 * GlobalExceptionHandler, whose catch-all would answer 500, and leaves every other error to it.
 *
 * <p>It is hidden from OpenAPI because {@link AdminClosedDayController} documents the errors.
 */
@Hidden
@RestControllerAdvice(assignableTypes = AdminClosedDayController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
class AdminClosedDayExceptionHandler {

    private final Clock clock;

    AdminClosedDayExceptionHandler(Clock clock) {
        this.clock = clock;
    }

    @ExceptionHandler
    ResponseEntity<ApiErrorResponse> handle(InvalidCatalogDataException exception, HttpServletRequest request) {
        return build(HttpStatus.BAD_REQUEST, "MALFORMED_REQUEST", exception, request);
    }

    @ExceptionHandler
    ResponseEntity<ApiErrorResponse> handle(ClosedDayAlreadyExistsException exception, HttpServletRequest request) {
        return build(HttpStatus.CONFLICT, "CLOSED_DAY_ALREADY_EXISTS", exception, request);
    }

    @ExceptionHandler
    ResponseEntity<ApiErrorResponse> handle(ClosedDayNotAllowedException exception, HttpServletRequest request) {
        return build(HttpStatus.UNPROCESSABLE_CONTENT, "CLOSED_DAY_NOT_ALLOWED", exception, request);
    }

    /** The messages of these exceptions are written by the application and carry no internal detail. */
    private ResponseEntity<ApiErrorResponse> build(
            HttpStatus status, String code, RuntimeException exception, HttpServletRequest request) {
        return ResponseEntity.status(status).body(new ApiErrorResponse(
                status.value(), code, exception.getMessage(), clock.instant().toString(), request.getRequestURI()));
    }
}
