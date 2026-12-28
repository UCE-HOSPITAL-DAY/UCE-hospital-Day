package ec.edu.uce.hospitaldia.scheduling.infrastructure.web;

import ec.edu.uce.hospitaldia.scheduling.application.AppointmentViewer;
import ec.edu.uce.hospitaldia.scheduling.application.GetAppointmentDetail;
import ec.edu.uce.hospitaldia.scheduling.application.ListPersonalAppointments;
import ec.edu.uce.hospitaldia.shared.security.Role;
import ec.edu.uce.hospitaldia.shared.web.ApiErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST adapter to read appointments. Who asks always comes from the validated access token, never
 * from the request, so no endpoint accepts a patient id.
 */
@RestController
@RequestMapping("/api/v1/appointments")
public class AppointmentQueryController {

    private static final String DEFAULT_SIZE = "10";
    private static final String ADMIN_AUTHORITY = Role.ADMIN.authority();

    private final ListPersonalAppointments listPersonalAppointments;
    private final GetAppointmentDetail getAppointmentDetail;

    public AppointmentQueryController(
            ListPersonalAppointments listPersonalAppointments, GetAppointmentDetail getAppointmentDetail) {
        this.listPersonalAppointments = listPersonalAppointments;
        this.getAppointmentDetail = getAppointmentDetail;
    }

    @Operation(
            summary = "List my appointments",
            description = "Returns one page of the authenticated patient's appointments in every status, the most "
                    + "recent first. Requires the PATIENT role.")
    @ApiResponse(responseCode = "200", description = "One page of the history; empty when the user has no profile")
    @ApiResponse(
            responseCode = "400",
            description = "MALFORMED_REQUEST: page is negative or size is not between 1 and 50",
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
    @GetMapping("/me")
    @PreAuthorize("hasRole('PATIENT')")
    public AppointmentHistoryResponse myAppointments(
            @AuthenticationPrincipal Jwt jwt,
            @Parameter(description = "Zero-based page number") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Page size, from 1 to 50") @RequestParam(defaultValue = DEFAULT_SIZE) int size) {
        return AppointmentHistoryResponse.of(listPersonalAppointments.historyOf(jwt.getSubject(), page, size));
    }

    @Operation(
            summary = "Get an appointment",
            description = "Returns one appointment to its patient, its assigned professional or an administrator.")
    @ApiResponse(responseCode = "200", description = "The appointment")
    @ApiResponse(
            responseCode = "400",
            description = "MALFORMED_REQUEST: the appointment id is not a UUID",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @ApiResponse(
            responseCode = "401",
            description = "Missing or invalid access token. The body is empty; see the WWW-Authenticate header",
            content = @Content)
    @ApiResponse(
            responseCode = "403",
            description = "FORBIDDEN: the user has no PATIENT, PROFESSIONAL or ADMIN role",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @ApiResponse(
            responseCode = "404",
            description = "NOT_FOUND: the appointment does not exist or the user may not see it",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @GetMapping("/{appointmentId}")
    @PreAuthorize("hasAnyRole('PATIENT', 'PROFESSIONAL', 'ADMIN')")
    public AppointmentResponse appointment(
            @PathVariable UUID appointmentId, @AuthenticationPrincipal Jwt jwt, Authentication authentication) {
        AppointmentViewer viewer = new AppointmentViewer(jwt.getSubject(), isAdmin(authentication));
        return AppointmentResponse.of(getAppointmentDetail.detailOf(appointmentId, viewer));
    }

    private static boolean isAdmin(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> ADMIN_AUTHORITY.equals(authority.getAuthority()));
    }
}
