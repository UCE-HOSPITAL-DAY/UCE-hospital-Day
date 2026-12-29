package ec.edu.uce.hospitaldia.scheduling.infrastructure.web;

import ec.edu.uce.hospitaldia.scheduling.application.PatientIdentityQuery;
import ec.edu.uce.hospitaldia.scheduling.application.PatientProfileRequiredException;
import ec.edu.uce.hospitaldia.scheduling.application.RescheduleAppointment;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/appointments")
public class AppointmentReschedulingController {

    private final RescheduleAppointment rescheduleAppointment;
    private final PatientIdentityQuery patientIdentity;

    public AppointmentReschedulingController(
            RescheduleAppointment rescheduleAppointment, PatientIdentityQuery patientIdentity) {
        this.rescheduleAppointment = rescheduleAppointment;
        this.patientIdentity = patientIdentity;
    }

    @Operation(
            summary = "Reschedule an appointment",
            description = "Moves a CONFIRMED appointment of the authenticated patient to a new start. Requires "
                    + "the PATIENT role. Allowed up to and including 30 minutes before the original start, by the "
                    + "server clock. The new start must be on the 15-minute grid, from 1 to 24 hours ahead, free "
                    + "in the professional's schedule and within the patient quota. The appointment keeps its "
                    + "professional, care unit and billing, and no new payment is created. If the new time is "
                    + "rejected, the original appointment stays as it was.")
    @ApiResponse(responseCode = "204", description = "Appointment rescheduled", content = @Content)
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
            description = "NOT_FOUND: the appointment does not exist or belongs to another patient",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @ApiResponse(
            responseCode = "409",
            description = "APPOINTMENT_NOT_CONFIRMED: the appointment is not CONFIRMED; or SLOT_UNAVAILABLE: the "
                    + "new slot is not free, the day is closed, or a database lock conflict rolled the change back",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @ApiResponse(
            responseCode = "422",
            description = "A rescheduling rule is not met: RESCHEDULE_DEADLINE_PASSED, SLOT_OFF_GRID, "
                    + "SLOT_OUTSIDE_BOOKING_WINDOW, PATIENT_QUOTA_EXCEEDED, PROFESSIONAL_NOT_IN_CARE_UNIT or "
                    + "PATIENT_PROFILE_REQUIRED",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @PatchMapping("/{appointmentId}/reschedule")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('PATIENT')")
    public void reschedule(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID appointmentId,
            @RequestBody RescheduleAppointmentRequest request) {
        UUID patientId =
                patientIdentity.patientIdOf(jwt.getSubject()).orElseThrow(PatientProfileRequiredException::new);
        rescheduleAppointment.reschedule(appointmentId, patientId, request.slotStart());
    }
}
