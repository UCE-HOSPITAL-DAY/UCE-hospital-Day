package ec.edu.uce.hospitaldia.scheduling.infrastructure.web;

import ec.edu.uce.hospitaldia.scheduling.application.PatientProfileRequiredException;
import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentNotActiveException;
import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentNotOwnedException;
import ec.edu.uce.hospitaldia.scheduling.domain.CancellationDeadlinePassedException;
import ec.edu.uce.hospitaldia.scheduling.domain.CancellationReasonRequiredException;
import ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException;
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
 * Maps the cancellation errors to the common ApiErrorResponse body (DP-153). It runs before
 * GlobalExceptionHandler and leaves every other error to it.
 *
 * <p>It is hidden from OpenAPI because {@link AppointmentCancellationController} documents the errors.
 */
@Hidden
@RestControllerAdvice(assignableTypes = AppointmentCancellationController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
class CancellationExceptionHandler {

    /** Same answer for a missing appointment and for one of another patient, so neither is revealed. */
    private static final String NOT_FOUND_MESSAGE = "Appointment not found";

    private final Clock clock;

    CancellationExceptionHandler(Clock clock) {
        this.clock = clock;
    }

    @ExceptionHandler
    ResponseEntity<ApiErrorResponse> handle(ResourceNotFoundException exception, HttpServletRequest request) {
        return build(HttpStatus.NOT_FOUND, "NOT_FOUND", NOT_FOUND_MESSAGE, request);
    }

    @ExceptionHandler
    ResponseEntity<ApiErrorResponse> handle(AppointmentNotOwnedException exception, HttpServletRequest request) {
        return build(HttpStatus.NOT_FOUND, "NOT_FOUND", NOT_FOUND_MESSAGE, request);
    }

    @ExceptionHandler
    ResponseEntity<ApiErrorResponse> handle(AppointmentNotActiveException exception, HttpServletRequest request) {
        return build(HttpStatus.CONFLICT, "APPOINTMENT_NOT_ACTIVE", exception.getMessage(), request);
    }

    @ExceptionHandler
    ResponseEntity<ApiErrorResponse> handle(
            CancellationDeadlinePassedException exception, HttpServletRequest request) {
        return build(HttpStatus.UNPROCESSABLE_CONTENT, "CANCELLATION_DEADLINE_PASSED", exception.getMessage(), request);
    }

    @ExceptionHandler
    ResponseEntity<ApiErrorResponse> handle(
            CancellationReasonRequiredException exception, HttpServletRequest request) {
        return build(HttpStatus.UNPROCESSABLE_CONTENT, "CANCELLATION_REASON_REQUIRED", exception.getMessage(), request);
    }

    @ExceptionHandler
    ResponseEntity<ApiErrorResponse> handle(PatientProfileRequiredException exception, HttpServletRequest request) {
        return build(HttpStatus.UNPROCESSABLE_CONTENT, "PATIENT_PROFILE_REQUIRED", exception.getMessage(), request);
    }

    private ResponseEntity<ApiErrorResponse> build(
            HttpStatus status, String code, String message, HttpServletRequest request) {
        return ResponseEntity.status(status).body(new ApiErrorResponse(
                status.value(), code, message, clock.instant().toString(), request.getRequestURI()));
    }
}
