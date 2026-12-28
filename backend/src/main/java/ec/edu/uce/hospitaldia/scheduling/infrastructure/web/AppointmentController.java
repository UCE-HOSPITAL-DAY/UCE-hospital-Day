package ec.edu.uce.hospitaldia.scheduling.infrastructure.web;

import ec.edu.uce.hospitaldia.scheduling.application.BookAppointment;
import ec.edu.uce.hospitaldia.scheduling.application.BookAppointmentCommand;
import ec.edu.uce.hospitaldia.scheduling.application.PatientEmail;
import ec.edu.uce.hospitaldia.scheduling.application.PatientIdentityQuery;
import ec.edu.uce.hospitaldia.scheduling.application.PatientProfileRequiredException;
import ec.edu.uce.hospitaldia.shared.web.ApiErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST adapter to book appointments (DP-143). Only patients can book, and only for themselves: the
 * patient comes from the validated access token, never from the body.
 */
@RestController
@RequestMapping("/api/v1/appointments")
public class AppointmentController {

    private static final String FREE_EXAMPLE = """
            {
              "appointmentId": "7b0c5a52-7d0e-4c39-9d5e-0f4f6f1f2a10",
              "status": "CONFIRMED",
              "billingMode": "FREE_STUDENT",
              "professionalId": "00000000-0000-4000-8000-000000000201",
              "careUnitId": "00000000-0000-4000-8000-000000000101",
              "start": "2027-03-01T14:00:00Z",
              "end": "2027-03-01T14:15:00Z"
            }""";

    private static final String PAID_EXAMPLE = """
            {
              "appointmentId": "7b0c5a52-7d0e-4c39-9d5e-0f4f6f1f2a11",
              "status": "PENDING",
              "billingMode": "SANDBOX_PAYMENT_REQUIRED",
              "professionalId": "00000000-0000-4000-8000-000000000201",
              "careUnitId": "00000000-0000-4000-8000-000000000101",
              "start": "2027-03-01T14:00:00Z",
              "end": "2027-03-01T14:15:00Z",
              "amountMinor": 1500,
              "currency": "USD",
              "holdExpiresAt": "2027-03-01T12:30:00Z"
            }""";

    private final BookAppointment bookAppointment;
    private final PatientIdentityQuery patientIdentity;

    public AppointmentController(BookAppointment bookAppointment, PatientIdentityQuery patientIdentity) {
        this.bookAppointment = bookAppointment;
        this.patientIdentity = patientIdentity;
    }

    @Operation(
            summary = "Book an appointment",
            description = "Books a 15-minute slot for the authenticated patient. Requires the PATIENT role. The "
                    + "server decides the billing: a verified active student gets a CONFIRMED appointment, and "
                    + "anyone else gets a PENDING one with the amount to pay before holdExpiresAt.")
    @ApiResponse(
            responseCode = "201",
            description = "Appointment booked: free and confirmed, or pending payment",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = BookedAppointmentResponse.class),
                    examples = {
                        @ExampleObject(name = "FREE_STUDENT", value = FREE_EXAMPLE),
                        @ExampleObject(name = "SANDBOX_PAYMENT_REQUIRED", value = PAID_EXAMPLE)
                    }))
    @ApiResponse(
            responseCode = "400",
            description = "MALFORMED_REQUEST: the body is missing, incomplete or malformed",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @ApiResponse(
            responseCode = "401",
            description = "Missing or invalid access token. The body is empty; see the WWW-Authenticate header",
            content = @Content)
    @ApiResponse(
            responseCode = "403",
            description = "FORBIDDEN: the user does not have the PATIENT role",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @ApiResponse(
            responseCode = "404",
            description = "NOT_FOUND: the care unit does not exist or is inactive",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @ApiResponse(
            responseCode = "409",
            description = "SLOT_UNAVAILABLE: the slot is not free, the patient has another appointment then, "
                    + "or a database lock conflict rolled the booking back",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @ApiResponse(
            responseCode = "422",
            description = "A booking rule is not met: PATIENT_PROFILE_REQUIRED, PATIENT_QUOTA_EXCEEDED, "
                    + "SLOT_OFF_GRID, SLOT_OUTSIDE_BOOKING_WINDOW, PROFESSIONAL_NOT_IN_CARE_UNIT or "
                    + "SERVICE_TARIFF_MISSING",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('PATIENT')")
    public BookedAppointmentResponse book(
            @AuthenticationPrincipal Jwt jwt, @RequestBody BookAppointmentRequest request) {
        UUID patientId =
                patientIdentity.patientIdOf(jwt.getSubject()).orElseThrow(PatientProfileRequiredException::new);
        return BookedAppointmentResponse.of(bookAppointment.book(new BookAppointmentCommand(
                patientId, patientEmail(jwt), request.professionalId(), request.careUnitId(), request.slotStart())));
    }

    private static PatientEmail patientEmail(Jwt jwt) {
        return new PatientEmail(
                jwt.getClaimAsString("email"), Boolean.TRUE.equals(jwt.getClaimAsBoolean("email_verified")));
    }
}
