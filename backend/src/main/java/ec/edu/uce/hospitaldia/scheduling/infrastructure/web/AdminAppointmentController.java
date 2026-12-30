package ec.edu.uce.hospitaldia.scheduling.infrastructure.web;

import ec.edu.uce.hospitaldia.scheduling.application.AdminAppointmentFilter;
import ec.edu.uce.hospitaldia.scheduling.application.ListAdminAppointments;
import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentStatus;
import ec.edu.uce.hospitaldia.shared.web.ApiErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST adapter of the administrator's appointment list (DP-223), "GET /admin/appointments" in
 * Confluence. Only an ADMIN can use it. It shows every patient's appointments with their contact, so
 * the administrator can find the ones to cancel (DP-224) when the hospital cannot attend them and
 * call the patients (BR-14).
 */
@RestController
@RequestMapping("/api/v1/admin/appointments")
public class AdminAppointmentController {

    private static final String DEFAULT_SIZE = "20";

    private final ListAdminAppointments listAdminAppointments;

    public AdminAppointmentController(ListAdminAppointments listAdminAppointments) {
        this.listAdminAppointments = listAdminAppointments;
    }

    @Operation(
            summary = "List and filter the appointments",
            description = "Returns one page of the appointments of every patient, the most recent start first, "
                    + "with the patient name and email. Every filter is optional. Requires the ADMIN role.")
    @ApiResponse(responseCode = "200", description = "One page of appointments")
    @ApiResponse(
            responseCode = "400",
            description = "MALFORMED_REQUEST: an id, the date or the status is not valid, the page is negative or "
                    + "the size is not between 1 and 50",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @ApiResponse(
            responseCode = "401",
            description = "Missing or invalid access token. The body is empty; see the WWW-Authenticate header",
            content = @Content)
    @ApiResponse(
            responseCode = "403",
            description = "FORBIDDEN: the user does not have the ADMIN role",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public AdminAppointmentPageResponse list(
            @Parameter(description = "Only this professional") @RequestParam(required = false) UUID professionalId,
            @Parameter(description = "Only this care unit") @RequestParam(required = false) UUID careUnitId,
            @Parameter(description = "Only this America/Guayaquil day, for example 2027-03-01")
                    @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @Parameter(description = "Only this status") @RequestParam(required = false) AppointmentStatus status,
            @Parameter(description = "Zero-based page number") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Page size, from 1 to 50") @RequestParam(defaultValue = DEFAULT_SIZE) int size) {
        AdminAppointmentFilter filter = new AdminAppointmentFilter(professionalId, careUnitId, date, status);
        return AdminAppointmentPageResponse.of(listAdminAppointments.list(filter, page, size));
    }
}
