package ec.edu.uce.hospitaldia.scheduling.infrastructure.web;

import ec.edu.uce.hospitaldia.scheduling.application.CancelAppointment;
import ec.edu.uce.hospitaldia.scheduling.application.CancelAppointmentAsAdmin;
import ec.edu.uce.hospitaldia.scheduling.application.PatientIdentityQuery;
import ec.edu.uce.hospitaldia.scheduling.application.PatientProfileRequiredException;
import ec.edu.uce.hospitaldia.shared.security.Role;
import ec.edu.uce.hospitaldia.shared.web.ApiErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST adapter to cancel an appointment. This is the only cancellation endpoint, with two paths: a
 * PATIENT cancels their own appointment (DP-153, N14) and an ADMIN cancels any active one with a
 * reason (DP-224, N18). The user comes from the validated access token, never from the request, and a
 * patient never reaches the administrative rule.
 */
@RestController
@RequestMapping("/api/v1/appointments")
public class AppointmentCancellationController {

    private final CancelAppointment cancelAppointment;
    private final CancelAppointmentAsAdmin cancelAppointmentAsAdmin;
    private final PatientIdentityQuery userIdentity;

    public AppointmentCancellationController(
            CancelAppointment cancelAppointment,
            CancelAppointmentAsAdmin cancelAppointmentAsAdmin,
            PatientIdentityQuery userIdentity) {
        this.cancelAppointment = cancelAppointment;
        this.cancelAppointmentAsAdmin = cancelAppointmentAsAdmin;
        this.userIdentity = userIdentity;
    }

    @Operation(
            summary = "Cancel an appointment",
            description = "Cancels a PENDING or CONFIRMED appointment; the slot becomes free again. A PATIENT "
                    + "cancels their own appointment up to and including 30 minutes before the start, by the "
                    + "server clock, without a body. An ADMIN cancels any active appointment at any time and must "
                    + "send a reason.")
    @ApiResponse(responseCode = "204", description = "Appointment cancelled", content = @Content)
    @ApiResponse(
            responseCode = "401",
            description = "Missing or invalid access token. The body is empty; see the WWW-Authenticate header",
            content = @Content)
    @ApiResponse(
            responseCode = "403",
            description = "FORBIDDEN: the user has neither the PATIENT nor the ADMIN role",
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
            description = "CANCELLATION_DEADLINE_PASSED: less than 30 minutes remain before the start (PATIENT); "
                    + "CANCELLATION_REASON_REQUIRED: the reason is missing, blank or longer than 500 characters "
                    + "(ADMIN); or PATIENT_PROFILE_REQUIRED",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @PatchMapping("/{appointmentId}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('PATIENT', 'ADMIN')")
    public void cancel(
            Authentication authentication,
            @PathVariable UUID appointmentId,
            @RequestBody(required = false) CancelAppointmentRequest request) {
        Jwt jwt = (Jwt) authentication.getPrincipal();
        // The local user id; every signed-in user gets a profile from /auth/me, whatever the role.
        UUID userId = userIdentity.patientIdOf(jwt.getSubject()).orElseThrow(PatientProfileRequiredException::new);
        if (isAdmin(authentication)) {
            cancelAppointmentAsAdmin.cancel(appointmentId, userId, request == null ? null : request.reason());
        } else {
            cancelAppointment.cancel(appointmentId, userId);
        }
    }

    private static boolean isAdmin(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> Role.ADMIN.authority().equals(authority.getAuthority()));
    }
}
