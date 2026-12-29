package ec.edu.uce.hospitaldia.scheduling.infrastructure.web;

import ec.edu.uce.hospitaldia.scheduling.application.GetProfessionalAgenda;
import ec.edu.uce.hospitaldia.scheduling.application.RecordAttendance;
import ec.edu.uce.hospitaldia.scheduling.domain.AvailabilityCalculator;
import ec.edu.uce.hospitaldia.shared.web.ApiErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST adapter for the signed-in professional: the agenda of one day and the attendance result of an
 * appointment (N16, BR-17). The professional comes from the validated access token, never from the
 * request.
 */
@RestController
@RequestMapping("/api/v1")
public class ProfessionalAppointmentController {

    private final GetProfessionalAgenda getProfessionalAgenda;
    private final RecordAttendance recordAttendance;
    private final Clock clock;

    public ProfessionalAppointmentController(
            GetProfessionalAgenda getProfessionalAgenda, RecordAttendance recordAttendance, Clock clock) {
        this.getProfessionalAgenda = getProfessionalAgenda;
        this.recordAttendance = recordAttendance;
        this.clock = clock;
    }

    @Operation(
            summary = "Read my agenda of the day",
            description = "Returns the signed-in professional's appointments of one America/Guayaquil day, in "
                    + "every status, ordered by start time. Requires the PROFESSIONAL role. Without a date, "
                    + "today in America/Guayaquil is used. A user who is not linked to a professional gets an "
                    + "empty list.")
    @ApiResponse(responseCode = "200", description = "Appointments of the day, possibly none")
    @ApiResponse(
            responseCode = "400",
            description = "MALFORMED_REQUEST: the date is not an ISO 8601 date (yyyy-MM-dd)",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @ApiResponse(
            responseCode = "401",
            description = "Missing or invalid access token. The body is empty; see the WWW-Authenticate header",
            content = @Content)
    @ApiResponse(
            responseCode = "403",
            description = "FORBIDDEN: the user does not have the PROFESSIONAL role",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @GetMapping("/professionals/me/appointments")
    @PreAuthorize("hasRole('PROFESSIONAL')")
    public List<AppointmentResponse> agenda(
            @AuthenticationPrincipal Jwt jwt,
            @Parameter(description = "America/Guayaquil day (yyyy-MM-dd); today when missing", example = "2027-03-01")
                    @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        LocalDate day =
                date != null ? date : LocalDate.ofInstant(clock.instant(), AvailabilityCalculator.INSTITUTION_ZONE);
        return getProfessionalAgenda.agendaOf(jwt.getSubject(), day).stream()
                .map(AppointmentResponse::of)
                .toList();
    }

    @Operation(
            summary = "Record the attendance of an appointment",
            description = "Sets a CONFIRMED appointment to ATTENDED (from its start) or NO_SHOW (from its end), by "
                    + "the server clock. Requires the PROFESSIONAL role, and only the professional assigned to the "
                    + "appointment may do it. Both results are final. The change is stored as an appointment event "
                    + "for Audit.")
    @ApiResponse(responseCode = "200", description = "Attendance recorded; the appointment with its new status")
    @ApiResponse(
            responseCode = "400",
            description = "MALFORMED_REQUEST: the body is missing or the status is not ATTENDED or NO_SHOW",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @ApiResponse(
            responseCode = "401",
            description = "Missing or invalid access token. The body is empty; see the WWW-Authenticate header",
            content = @Content)
    @ApiResponse(
            responseCode = "403",
            description = "FORBIDDEN: the user does not have the PROFESSIONAL role or is not the assigned professional",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @ApiResponse(
            responseCode = "404",
            description = "NOT_FOUND: the appointment does not exist",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @ApiResponse(
            responseCode = "409",
            description = "APPOINTMENT_NOT_CONFIRMED: the appointment is PENDING, ATTENDED, NO_SHOW or CANCELLED",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @ApiResponse(
            responseCode = "422",
            description = "ATTENDANCE_TOO_EARLY: ATTENDED before the start or NO_SHOW before the end",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @PatchMapping("/appointments/{appointmentId}/status")
    @PreAuthorize("hasRole('PROFESSIONAL')")
    public AppointmentResponse updateStatus(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID appointmentId,
            @RequestBody RecordAttendanceRequest request) {
        return AppointmentResponse.of(recordAttendance.record(appointmentId, jwt.getSubject(), request.status()));
    }
}
