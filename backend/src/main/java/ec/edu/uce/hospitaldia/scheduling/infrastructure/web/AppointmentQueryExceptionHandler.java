package ec.edu.uce.hospitaldia.scheduling.infrastructure.web;

import ec.edu.uce.hospitaldia.scheduling.application.InvalidPageRequestException;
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
 * Maps an invalid page request to the common ApiErrorResponse body. It runs before
 * GlobalExceptionHandler, whose catch-all would answer 500, and leaves every other error to it.
 *
 * <p>It is hidden from OpenAPI because {@link AppointmentQueryController} documents the error.
 */
@Hidden
@RestControllerAdvice(assignableTypes = {AppointmentQueryController.class, AdminAppointmentController.class})
@Order(Ordered.HIGHEST_PRECEDENCE)
class AppointmentQueryExceptionHandler {

    private final Clock clock;

    AppointmentQueryExceptionHandler(Clock clock) {
        this.clock = clock;
    }

    @ExceptionHandler
    ResponseEntity<ApiErrorResponse> handle(InvalidPageRequestException exception, HttpServletRequest request) {
        HttpStatus status = HttpStatus.BAD_REQUEST;
        return ResponseEntity.status(status).body(new ApiErrorResponse(
                status.value(), "MALFORMED_REQUEST", exception.getMessage(), clock.instant().toString(),
                request.getRequestURI()));
    }
}
