package ec.edu.uce.hospitaldia.catalog.infrastructure.web;

import ec.edu.uce.hospitaldia.catalog.application.DuplicateCareUnitNameException;
import ec.edu.uce.hospitaldia.catalog.application.InvalidPageRequestException;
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
 * Maps the care unit administration errors to the common ApiErrorResponse body (DP-165). It runs
 * before GlobalExceptionHandler, whose catch-all would answer 500, and leaves every other error to it.
 *
 * <p>It is hidden from OpenAPI because {@link AdminCareUnitController} documents the errors.
 */
@Hidden
@RestControllerAdvice(assignableTypes = AdminCareUnitController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
class AdminCareUnitExceptionHandler {

    private final Clock clock;

    AdminCareUnitExceptionHandler(Clock clock) {
        this.clock = clock;
    }

    @ExceptionHandler
    ResponseEntity<ApiErrorResponse> handle(InvalidCatalogDataException exception, HttpServletRequest request) {
        return build(HttpStatus.BAD_REQUEST, "MALFORMED_REQUEST", exception, request);
    }

    @ExceptionHandler
    ResponseEntity<ApiErrorResponse> handle(InvalidPageRequestException exception, HttpServletRequest request) {
        return build(HttpStatus.BAD_REQUEST, "MALFORMED_REQUEST", exception, request);
    }

    @ExceptionHandler
    ResponseEntity<ApiErrorResponse> handle(DuplicateCareUnitNameException exception, HttpServletRequest request) {
        return build(HttpStatus.CONFLICT, "CARE_UNIT_NAME_TAKEN", exception, request);
    }

    /** The messages of these exceptions are written by the application and carry no internal detail. */
    private ResponseEntity<ApiErrorResponse> build(
            HttpStatus status, String code, RuntimeException exception, HttpServletRequest request) {
        return ResponseEntity.status(status).body(new ApiErrorResponse(
                status.value(), code, exception.getMessage(), clock.instant().toString(), request.getRequestURI()));
    }
}
