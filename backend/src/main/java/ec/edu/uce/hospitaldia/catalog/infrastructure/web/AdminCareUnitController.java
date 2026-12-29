package ec.edu.uce.hospitaldia.catalog.infrastructure.web;

import ec.edu.uce.hospitaldia.catalog.application.CareUnitAdministrationQueries;
import ec.edu.uce.hospitaldia.catalog.application.ManageCareUnit;
import ec.edu.uce.hospitaldia.shared.web.ApiErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST adapter to manage the care units and their uniform tariff (DP-165). Only an ADMIN can use it.
 * There is no delete: a unit is deactivated and its historical records stay (BR-09).
 */
@RestController
@RequestMapping("/api/v1/admin/units")
public class AdminCareUnitController {

    private final ManageCareUnit manageCareUnit;
    private final CareUnitAdministrationQueries careUnits;

    public AdminCareUnitController(ManageCareUnit manageCareUnit, CareUnitAdministrationQueries careUnits) {
        this.manageCareUnit = manageCareUnit;
        this.careUnits = careUnits;
    }

    @Operation(
            summary = "List the care units",
            description = "Returns one page of the active and inactive care units with their tariff, ordered by "
                    + "name. Requires the ADMIN role.")
    @ApiResponse(responseCode = "200", description = "One page of the care units")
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
            description = "FORBIDDEN: the user does not have the ADMIN role",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public AdminCareUnitPageResponse list(
            @Parameter(description = "Zero-based page number") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Page size, from 1 to 50") @RequestParam(defaultValue = "10") int size) {
        return AdminCareUnitPageResponse.of(careUnits.careUnits(page, size));
    }

    @Operation(
            summary = "Create a care unit",
            description = "Creates an active care unit, with or without a tariff. Requires the ADMIN role.")
    @ApiResponse(responseCode = "201", description = "The created care unit")
    @ApiResponse(
            responseCode = "400",
            description = "MALFORMED_REQUEST: a field is missing, too long or not valid, or the tariff is incomplete, "
                    + "not positive or not in USD",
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
            description = "CARE_UNIT_NAME_TAKEN: another care unit, active or not, has the same name",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public AdminCareUnitResponse create(@RequestBody CreateCareUnitRequest request) {
        return detailOf(manageCareUnit.create(request.toCommand()));
    }

    @Operation(
            summary = "Get a care unit",
            description = "Returns a care unit, active or not, with its tariff. Requires the ADMIN role.")
    @ApiResponse(responseCode = "200", description = "The care unit")
    @ApiResponse(
            responseCode = "400",
            description = "MALFORMED_REQUEST: the care unit id is not a UUID",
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
            description = "NOT_FOUND: the care unit does not exist",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @GetMapping("/{careUnitId}")
    @PreAuthorize("hasRole('ADMIN')")
    public AdminCareUnitResponse get(@PathVariable UUID careUnitId) {
        return detailOf(careUnitId);
    }

    @Operation(
            summary = "Change a care unit",
            description = "Changes only the fields that are sent. A null tariff removes it, and active turns the "
                    + "unit off or on again. Booked appointments keep their price. Requires the ADMIN role.")
    @ApiResponse(responseCode = "200", description = "The care unit after the change")
    @ApiResponse(
            responseCode = "400",
            description = "MALFORMED_REQUEST: a field is missing, too long or not valid, or the tariff is incomplete, "
                    + "not positive or not in USD",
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
            description = "NOT_FOUND: the care unit does not exist",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @ApiResponse(
            responseCode = "409",
            description = "CARE_UNIT_NAME_TAKEN: another care unit, active or not, has the same name",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @PatchMapping("/{careUnitId}")
    @PreAuthorize("hasRole('ADMIN')")
    public AdminCareUnitResponse update(@PathVariable UUID careUnitId, @RequestBody UpdateCareUnitRequest request) {
        manageCareUnit.change(careUnitId, request.toChanges());
        return detailOf(careUnitId);
    }

    private AdminCareUnitResponse detailOf(UUID careUnitId) {
        return AdminCareUnitResponse.of(careUnits.careUnit(careUnitId));
    }
}
