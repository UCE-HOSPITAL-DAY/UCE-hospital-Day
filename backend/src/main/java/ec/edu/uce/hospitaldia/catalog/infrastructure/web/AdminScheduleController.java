package ec.edu.uce.hospitaldia.catalog.infrastructure.web;

import ec.edu.uce.hospitaldia.catalog.application.ManageSchedules;
import ec.edu.uce.hospitaldia.catalog.application.ScheduleAdministrationQueries;
import ec.edu.uce.hospitaldia.shared.web.ApiErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST adapter to manage the weekly schedules of the professionals. Only an ADMIN can use it. Every block
 * stays within the institutional hours: Monday to Friday, 07:30 to 16:00, on the 15-minute grid (BR-01,
 * BR-13). There is no delete: a block is deactivated and offers no more slots.
 */
@RestController
@RequestMapping("/api/v1/admin")
public class AdminScheduleController {

    private final ManageSchedules manageSchedules;
    private final ScheduleAdministrationQueries schedules;

    public AdminScheduleController(ManageSchedules manageSchedules, ScheduleAdministrationQueries schedules) {
        this.manageSchedules = manageSchedules;
        this.schedules = schedules;
    }

    @Operation(
            summary = "List the weekly schedule of a professional",
            description = "Returns the active and inactive blocks, ordered by day and start time, in "
                    + "America/Guayaquil local time. Requires the ADMIN role.")
    @ApiResponse(responseCode = "200", description = "The blocks of the weekly schedule")
    @ApiResponse(
            responseCode = "400",
            description = "MALFORMED_REQUEST: the professional id is not a UUID",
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
    @ApiResponse(
            responseCode = "404",
            description = "NOT_FOUND: the professional does not exist",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @GetMapping("/professionals/{professionalId}/schedules")
    @PreAuthorize("hasRole('ADMIN')")
    public List<AdminScheduleResponse> list(@PathVariable UUID professionalId) {
        return schedules.schedulesOf(professionalId).stream().map(AdminScheduleResponse::of).toList();
    }

    @Operation(
            summary = "Add a block to the weekly schedule of a professional",
            description = "Creates an active block within the institutional hours. Requires the ADMIN role.")
    @ApiResponse(responseCode = "201", description = "The created block")
    @ApiResponse(
            responseCode = "400",
            description = "MALFORMED_REQUEST: a field is missing or not valid, or the professional id is not a UUID",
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
    @ApiResponse(
            responseCode = "404",
            description = "NOT_FOUND: the professional does not exist",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @ApiResponse(
            responseCode = "422",
            description = "SCHEDULE_OUTSIDE_INSTITUTIONAL_HOURS: the block is not Monday to Friday, not between "
                    + "07:30 and 16:00, not on the 15-minute grid, or does not start before it ends",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @PostMapping("/professionals/{professionalId}/schedules")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public AdminScheduleResponse create(
            @PathVariable UUID professionalId, @RequestBody CreateScheduleRequest request) {
        return AdminScheduleResponse.of(manageSchedules.create(professionalId, request.toNewSchedule()));
    }

    @Operation(
            summary = "Change or deactivate a block of a weekly schedule",
            description = "Changes only the fields that are sent: day, start, end, or active to turn the block off "
                    + "or on again. The resulting block must stay within the institutional hours. Requires the "
                    + "ADMIN role.")
    @ApiResponse(responseCode = "200", description = "The block after the change")
    @ApiResponse(
            responseCode = "400",
            description = "MALFORMED_REQUEST: a field is null or not valid, or the schedule id is not a UUID",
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
    @ApiResponse(
            responseCode = "404",
            description = "NOT_FOUND: the block does not exist",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @ApiResponse(
            responseCode = "422",
            description = "SCHEDULE_OUTSIDE_INSTITUTIONAL_HOURS: the changed block would fall outside the "
                    + "institutional hours",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @PatchMapping("/schedules/{scheduleId}")
    @PreAuthorize("hasRole('ADMIN')")
    public AdminScheduleResponse update(@PathVariable UUID scheduleId, @RequestBody UpdateScheduleRequest request) {
        return AdminScheduleResponse.of(manageSchedules.change(scheduleId, request.toChanges()));
    }
}
