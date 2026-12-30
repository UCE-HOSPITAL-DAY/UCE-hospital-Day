package ec.edu.uce.hospitaldia.catalog.infrastructure.web;

import ec.edu.uce.hospitaldia.catalog.domain.InvalidCatalogDataException;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;

/** Body to register a closed day. The domain checks the dates. */
public record CreateClosedDayRequest(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, type = "string", format = "date",
                example = "2027-01-01", description = "America/Guayaquil date, Monday to Friday")
                LocalDate date,
        @Schema(example = "Año Nuevo", description = "Optional, up to 500 characters") String description) {

    LocalDate requiredDate() {
        // A missing date is a malformed request (400), not a server error.
        if (date == null) {
            throw new InvalidCatalogDataException("date is required");
        }
        return date;
    }
}
