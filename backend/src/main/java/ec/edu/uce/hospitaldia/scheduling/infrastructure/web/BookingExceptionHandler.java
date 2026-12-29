package ec.edu.uce.hospitaldia.scheduling.infrastructure.web;

import ec.edu.uce.hospitaldia.scheduling.application.MissingServiceTariffException;
import ec.edu.uce.hospitaldia.scheduling.application.PatientProfileRequiredException;
import ec.edu.uce.hospitaldia.scheduling.application.ProfessionalNotInCareUnitException;
import ec.edu.uce.hospitaldia.scheduling.application.SlotOutsideBookingWindowException;
import ec.edu.uce.hospitaldia.scheduling.application.SlotUnavailableException;
import ec.edu.uce.hospitaldia.scheduling.domain.PatientQuotaExceededException;
import ec.edu.uce.hospitaldia.scheduling.domain.SlotOffGridException;
import ec.edu.uce.hospitaldia.shared.web.ApiErrorResponse;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Maps the booking errors to the common ApiErrorResponse body (DP-143). It runs before
 * GlobalExceptionHandler, whose catch-all would answer 500, and leaves every other error to it.
 *
 * <p>It is hidden from OpenAPI because springdoc would add these errors to every endpoint;
 * {@link AppointmentController} and {@link AppointmentReschedulingController} document them.
 */
@Hidden
@RestControllerAdvice(assignableTypes = {AppointmentController.class, AppointmentReschedulingController.class})
@Order(Ordered.HIGHEST_PRECEDENCE)
class BookingExceptionHandler {

    private final Clock clock;

    BookingExceptionHandler(Clock clock) {
        this.clock = clock;
    }

    @ExceptionHandler
    ResponseEntity<ApiErrorResponse> handle(SlotUnavailableException exception, HttpServletRequest request) {
        return build(HttpStatus.CONFLICT, "SLOT_UNAVAILABLE", exception, request);
    }

    /**
     * A deadlock or a lock timeout in PostgreSQL rolls the booking back (DP-137). The client can choose
     * the slot again, so it gets the same answer as a taken slot. The exception message contains SQL,
     * so it is never sent.
     */
    @ExceptionHandler
    ResponseEntity<ApiErrorResponse> handle(PessimisticLockingFailureException exception, HttpServletRequest request) {
        return build(HttpStatus.CONFLICT, "SLOT_UNAVAILABLE", "The slot is no longer available", request);
    }

    @ExceptionHandler
    ResponseEntity<ApiErrorResponse> handle(PatientProfileRequiredException exception, HttpServletRequest request) {
        return build(HttpStatus.UNPROCESSABLE_CONTENT, "PATIENT_PROFILE_REQUIRED", exception, request);
    }

    @ExceptionHandler
    ResponseEntity<ApiErrorResponse> handle(PatientQuotaExceededException exception, HttpServletRequest request) {
        return build(HttpStatus.UNPROCESSABLE_CONTENT, "PATIENT_QUOTA_EXCEEDED", exception, request);
    }

    @ExceptionHandler
    ResponseEntity<ApiErrorResponse> handle(SlotOffGridException exception, HttpServletRequest request) {
        return build(HttpStatus.UNPROCESSABLE_CONTENT, "SLOT_OFF_GRID", exception, request);
    }

    @ExceptionHandler
    ResponseEntity<ApiErrorResponse> handle(SlotOutsideBookingWindowException exception, HttpServletRequest request) {
        return build(HttpStatus.UNPROCESSABLE_CONTENT, "SLOT_OUTSIDE_BOOKING_WINDOW", exception, request);
    }

    @ExceptionHandler
    ResponseEntity<ApiErrorResponse> handle(ProfessionalNotInCareUnitException exception, HttpServletRequest request) {
        return build(HttpStatus.UNPROCESSABLE_CONTENT, "PROFESSIONAL_NOT_IN_CARE_UNIT", exception, request);
    }

    @ExceptionHandler
    ResponseEntity<ApiErrorResponse> handle(MissingServiceTariffException exception, HttpServletRequest request) {
        return build(HttpStatus.UNPROCESSABLE_CONTENT, "SERVICE_TARIFF_MISSING", exception, request);
    }

    /** The messages of these exceptions are written by the application and carry no internal detail. */
    private ResponseEntity<ApiErrorResponse> build(
            HttpStatus status, String code, RuntimeException exception, HttpServletRequest request) {
        return build(status, code, exception.getMessage(), request);
    }

    private ResponseEntity<ApiErrorResponse> build(
            HttpStatus status, String code, String message, HttpServletRequest request) {
        return ResponseEntity.status(status).body(new ApiErrorResponse(
                status.value(), code, message, clock.instant().toString(), request.getRequestURI()));
    }
}
