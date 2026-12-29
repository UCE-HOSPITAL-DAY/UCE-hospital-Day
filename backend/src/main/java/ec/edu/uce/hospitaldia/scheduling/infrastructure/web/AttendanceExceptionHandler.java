package ec.edu.uce.hospitaldia.scheduling.infrastructure.web;

import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentNotConfirmedException;
import ec.edu.uce.hospitaldia.scheduling.domain.AttendanceNotAllowedException;
import ec.edu.uce.hospitaldia.scheduling.domain.AttendanceTooEarlyException;
import ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException;
import ec.edu.uce.hospitaldia.shared.web.ApiErrorResponse;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Maps the attendance errors to the common ApiErrorResponse body. It runs before GlobalExceptionHandler
 * and leaves every other error to it.
 *
 * <p>It is hidden from OpenAPI because {@link ProfessionalAppointmentController} documents the errors.
 */
@Hidden
@RestControllerAdvice(assignableTypes = ProfessionalAppointmentController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
class AttendanceExceptionHandler {

    // Same challenge and message as a missing role, so an unassigned professional learns nothing more.
    private static final String INSUFFICIENT_SCOPE = "Bearer error=\"insufficient_scope\"";
    private static final String FORBIDDEN_MESSAGE = "You do not have permission to access this resource.";

    private final Clock clock;

    AttendanceExceptionHandler(Clock clock) {
        this.clock = clock;
    }

    @ExceptionHandler
    ResponseEntity<ApiErrorResponse> handle(ResourceNotFoundException exception, HttpServletRequest request) {
        return build(HttpStatus.NOT_FOUND, "NOT_FOUND", "Appointment not found", request);
    }

    @ExceptionHandler
    ResponseEntity<ApiErrorResponse> handle(AttendanceNotAllowedException exception, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .header(HttpHeaders.WWW_AUTHENTICATE, INSUFFICIENT_SCOPE)
                .body(body(HttpStatus.FORBIDDEN, "FORBIDDEN", FORBIDDEN_MESSAGE, request));
    }

    @ExceptionHandler
    ResponseEntity<ApiErrorResponse> handle(AppointmentNotConfirmedException exception, HttpServletRequest request) {
        return build(HttpStatus.CONFLICT, "APPOINTMENT_NOT_CONFIRMED", exception.getMessage(), request);
    }

    @ExceptionHandler
    ResponseEntity<ApiErrorResponse> handle(AttendanceTooEarlyException exception, HttpServletRequest request) {
        return build(HttpStatus.UNPROCESSABLE_CONTENT, "ATTENDANCE_TOO_EARLY", exception.getMessage(), request);
    }

    private ResponseEntity<ApiErrorResponse> build(
            HttpStatus status, String code, String message, HttpServletRequest request) {
        return ResponseEntity.status(status).body(body(status, code, message, request));
    }

    private ApiErrorResponse body(HttpStatus status, String code, String message, HttpServletRequest request) {
        return new ApiErrorResponse(status.value(), code, message, clock.instant().toString(), request.getRequestURI());
    }
}
