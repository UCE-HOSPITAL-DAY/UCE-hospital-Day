package ec.edu.uce.hospitaldia.scheduling.infrastructure.web;

import ec.edu.uce.hospitaldia.scheduling.application.CancelAppointment;
import ec.edu.uce.hospitaldia.scheduling.application.PatientIdentityQuery;
import ec.edu.uce.hospitaldia.scheduling.application.PatientProfileRequiredException;
import ec.edu.uce.hospitaldia.shared.web.ApiErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST adapter to cancel an appointment (DP-153, N14). This is the only cancellation endpoint: today
 * it serves the PATIENT path, and N18 will add the ADMIN path with its mandatory reason to the same
 * contract. The patient comes from the validated access token, never from the request.
 */
@RestController
@RequestMapping("/api/v1/appointments")
public class AppointmentCancellationController {

    private final CancelAppointment cancelAppointment;
    private final PatientIdentityQuery patientIdentity;

    public AppointmentCancellationController(
            CancelAppointment cancelAppointment, PatientIdentityQuery patientIdentity) {
        this.cancelAppointment = cancelAppointment;
        this.patientIdentity = patientIdentity;
    }

    @Operation(
            summary = "Cancel an appointment",
            description = "Cancels a PENDING or CONFIRMED appointment of the authenticated patient. Requires the "
                    + "PATIENT role. Allowed up to and including 30 minutes before the start, by the server clock. "
                    + "The slot becomes free again.")
    @ApiResponse(responseCode = "204", description = "Appointment cancelled", content = @Content)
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
            description = "NOT_FOUND: the appointment does not exist or belongs to another patient",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @ApiResponse(
            responseCode = "409",
            description = "APPOINTMENT_NOT_ACTIVE: the appointment is already ATTENDED, NO_SHOW or CANCELLED",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @ApiResponse(
            responseCode = "422",
            description = "CANCELLATION_DEADLINE_PASSED: less than 30 minutes remain before the start; or "
                    + "PATIENT_PROFILE_REQUIRED",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @PatchMapping("/{appointmentId}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('PATIENT')")
    public void cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID appointmentId) {
        UUID patientId =
                patientIdentity.patientIdOf(jwt.getSubject()).orElseThrow(PatientProfileRequiredException::new);
        cancelAppointment.cancel(appointmentId, patientId);
    }
}
