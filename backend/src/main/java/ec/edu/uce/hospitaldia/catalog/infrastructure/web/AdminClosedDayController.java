package ec.edu.uce.hospitaldia.catalog.infrastructure.web;

import ec.edu.uce.hospitaldia.catalog.application.ManageClosedDays;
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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST adapter to manage the institutional closed days (DP-222, BR-14). Only an ADMIN can use it. A
 * closed day blocks every booking and rescheduling into that date. It is registered from 12 months
 * ahead until 36 hours before the day opens at 07:30, only Monday to Friday, and it can be removed only
 * before the day starts.
 */
@RestController
@RequestMapping("/api/v1/admin/closed-days")
public class AdminClosedDayController {

    private final ManageClosedDays manageClosedDays;

    public AdminClosedDayController(ManageClosedDays manageClosedDays) {
        this.manageClosedDays = manageClosedDays;
    }

    @Operation(
            summary = "List the closed days",
            description = "Returns every closed day, past and future, ordered by date. Requires the ADMIN role.")
    @ApiResponse(responseCode = "200", description = "The closed days")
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
    public List<AdminClosedDayResponse> list() {
        return manageClosedDays.list().stream().map(AdminClosedDayResponse::of).toList();
    }

    @Operation(
            summary = "Register a closed day",
            description = "Closes a Monday to Friday date for bookings and rescheduling. It must be registered "
                    + "at least 36 hours before the day opens at 07:30 and at most 12 months ahead. Requires the "
                    + "ADMIN role.")
    @ApiResponse(responseCode = "201", description = "The registered closed day")
    @ApiResponse(
            responseCode = "400",
            description = "MALFORMED_REQUEST: the date is missing or not valid, or the description is too long",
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
            responseCode = "409",
            description = "CLOSED_DAY_ALREADY_EXISTS: the date is already closed",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @ApiResponse(
            responseCode = "422",
            description = "CLOSED_DAY_NOT_ALLOWED: a weekend, less than 36 hours before it opens, or more than "
                    + "12 months ahead",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public AdminClosedDayResponse register(@RequestBody CreateClosedDayRequest request) {
        return AdminClosedDayResponse.of(manageClosedDays.register(request.requiredDate(), request.description()));
    }

    @Operation(
            summary = "Remove a closed day",
            description = "Opens the date again for bookings. Only a closed day that has not started can be "
                    + "removed; past ones stay as a record. Requires the ADMIN role.")
    @ApiResponse(responseCode = "204", description = "The closed day was removed", content = @Content)
    @ApiResponse(
            responseCode = "400",
            description = "MALFORMED_REQUEST: the closed day id is not a UUID",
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
            description = "NOT_FOUND: the closed day does not exist",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @ApiResponse(
            responseCode = "422",
            description = "CLOSED_DAY_NOT_ALLOWED: the day has already started or passed",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @DeleteMapping("/{closedDayId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('ADMIN')")
    public void remove(@PathVariable UUID closedDayId) {
        manageClosedDays.remove(closedDayId);
    }
}
