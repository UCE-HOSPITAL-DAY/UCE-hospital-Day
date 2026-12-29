package ec.edu.uce.hospitaldia.catalog.infrastructure.web;

import ec.edu.uce.hospitaldia.catalog.application.ManageProfessional;
import ec.edu.uce.hospitaldia.catalog.application.ProfessionalAdministrationQueries;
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
 * REST adapter to manage the professionals. Only an ADMIN can use it. There is no delete: a
 * professional is deactivated and their appointment history stays (BR-09).
 */
@RestController
@RequestMapping("/api/v1/admin/professionals")
public class AdminProfessionalController {

    private final ManageProfessional manageProfessional;
    private final ProfessionalAdministrationQueries professionals;

    public AdminProfessionalController(
            ManageProfessional manageProfessional, ProfessionalAdministrationQueries professionals) {
        this.manageProfessional = manageProfessional;
        this.professionals = professionals;
    }

    @Operation(
            summary = "List the professionals",
            description = "Returns one page of the active and inactive professionals, ordered by display name. "
                    + "Requires the ADMIN role.")
    @ApiResponse(responseCode = "200", description = "One page of the professionals")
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
    public AdminProfessionalPageResponse list(
            @Parameter(description = "Zero-based page number") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Page size, from 1 to 50") @RequestParam(defaultValue = "10") int size) {
        return AdminProfessionalPageResponse.of(professionals.professionals(page, size));
    }

    @Operation(
            summary = "Create a professional",
            description = "Creates an active professional linked to a user and placed in an active care unit. "
                    + "Requires the ADMIN role.")
    @ApiResponse(responseCode = "201", description = "The created professional")
    @ApiResponse(
            responseCode = "400",
            description = "MALFORMED_REQUEST: a field is missing, blank, too long or not valid",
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
            description = "PROFESSIONAL_USER_TAKEN: the user is already linked to another professional",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @ApiResponse(
            responseCode = "422",
            description = "CARE_UNIT_NOT_ASSIGNABLE: the care unit does not exist or is inactive",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public AdminProfessionalResponse create(@RequestBody CreateProfessionalRequest request) {
        return detailOf(manageProfessional.create(request.toNewProfessional()));
    }

    @Operation(
            summary = "Get a professional",
            description = "Returns a professional, active or not. Requires the ADMIN role.")
    @ApiResponse(responseCode = "200", description = "The professional")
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
    @GetMapping("/{professionalId}")
    @PreAuthorize("hasRole('ADMIN')")
    public AdminProfessionalResponse get(@PathVariable UUID professionalId) {
        return detailOf(professionalId);
    }

    @Operation(
            summary = "Change a professional",
            description = "Changes only the fields that are sent: the care unit, the display name, or active to "
                    + "turn the professional off or on again. Past appointments keep their care unit. Requires the "
                    + "ADMIN role.")
    @ApiResponse(responseCode = "200", description = "The professional after the change")
    @ApiResponse(
            responseCode = "400",
            description = "MALFORMED_REQUEST: a field is null, blank, too long or not valid",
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
            description = "CARE_UNIT_NOT_ASSIGNABLE: the new care unit does not exist or is inactive",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @PatchMapping("/{professionalId}")
    @PreAuthorize("hasRole('ADMIN')")
    public AdminProfessionalResponse update(
            @PathVariable UUID professionalId, @RequestBody UpdateProfessionalRequest request) {
        manageProfessional.change(professionalId, request.toChanges());
        return detailOf(professionalId);
    }

    private AdminProfessionalResponse detailOf(UUID professionalId) {
        return AdminProfessionalResponse.of(professionals.professional(professionalId));
    }
}
