package ec.edu.uce.hospitaldia.catalog.infrastructure.web;

import ec.edu.uce.hospitaldia.catalog.application.CatalogQueries;
import ec.edu.uce.hospitaldia.catalog.application.ClosedDayNotice;
import ec.edu.uce.hospitaldia.shared.web.ApiErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST adapter that tells a patient which days have no attention (DP-355, BR-14). It shows only the date
 * and description of each closed day; managing them stays in {@link AdminClosedDayController}.
 */
@RestController
@RequestMapping("/api/v1/closed-days")
public class ClosedDayController {

    private final CatalogQueries catalogQueries;

    public ClosedDayController(CatalogQueries catalogQueries) {
        this.catalogQueries = catalogQueries;
    }

    @Operation(
            summary = "List the closed days of a date range",
            description = "Returns the date and description of the closed days between from and to, both included,"
                    + " ordered by date. Requires the PATIENT role.")
    @ApiResponse(responseCode = "200", description = "The closed days of the range; empty when there are none")
    @ApiResponse(
            responseCode = "400",
            description = "MALFORMED_REQUEST or BAD_REQUEST: a date is missing or is not yyyy-MM-dd",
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
    @GetMapping
    @PreAuthorize("hasRole('PATIENT')")
    public List<ClosedDayNotice> list(
            @Parameter(description = "First America/Guayaquil day, for example 2027-01-01")
                    @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @Parameter(description = "Last America/Guayaquil day, included")
                    @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return catalogQueries.closedDaysBetween(from, to);
    }
}
