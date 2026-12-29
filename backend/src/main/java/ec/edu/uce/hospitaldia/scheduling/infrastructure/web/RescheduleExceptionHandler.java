package ec.edu.uce.hospitaldia.scheduling.infrastructure.web;

import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentNotConfirmedException;
import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentNotOwnedException;
import ec.edu.uce.hospitaldia.scheduling.domain.ReplacementOutsideBookingWindowException;
import ec.edu.uce.hospitaldia.scheduling.domain.RescheduleDeadlinePassedException;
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
 * Maps the errors that only rescheduling can raise to the common ApiErrorResponse body (DP-160). The
 * errors it shares with booking are mapped by {@link BookingExceptionHandler}, which also serves
 * {@link AppointmentReschedulingController}. It runs before GlobalExceptionHandler and leaves every
 * other error to it.
 *
 * <p>It is hidden from OpenAPI because {@link AppointmentReschedulingController} documents the errors.
 */
@Hidden
@RestControllerAdvice(assignableTypes = AppointmentReschedulingController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
class RescheduleExceptionHandler {

    /** Same answer for a missing appointment and for one of another patient, so neither is revealed. */
    private static final String NOT_FOUND_MESSAGE = "Appointment not found";

    private final Clock clock;

    RescheduleExceptionHandler(Clock clock) {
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
    ResponseEntity<ApiErrorResponse> handle(
            AppointmentNotConfirmedException exception, HttpServletRequest request) {
        return build(HttpStatus.CONFLICT, "APPOINTMENT_NOT_CONFIRMED", exception.getMessage(), request);
    }

    @ExceptionHandler
    ResponseEntity<ApiErrorResponse> handle(
            RescheduleDeadlinePassedException exception, HttpServletRequest request) {
        return build(HttpStatus.UNPROCESSABLE_CONTENT, "RESCHEDULE_DEADLINE_PASSED", exception.getMessage(), request);
    }

    /** Same code as booking: the new start breaks the same 1 to 24 hour window (BR-05). */
    @ExceptionHandler
    ResponseEntity<ApiErrorResponse> handle(
            ReplacementOutsideBookingWindowException exception, HttpServletRequest request) {
        return build(HttpStatus.UNPROCESSABLE_CONTENT, "SLOT_OUTSIDE_BOOKING_WINDOW", exception.getMessage(), request);
    }

    private ResponseEntity<ApiErrorResponse> build(
            HttpStatus status, String code, String message, HttpServletRequest request) {
        return ResponseEntity.status(status).body(new ApiErrorResponse(
                status.value(), code, message, clock.instant().toString(), request.getRequestURI()));
    }
}
