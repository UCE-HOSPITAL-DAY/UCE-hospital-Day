package ec.edu.uce.hospitaldia.catalog.infrastructure.web;

import ec.edu.uce.hospitaldia.catalog.domain.ClosedDay;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.UUID;

/** A closed day, as the administration screens show it. */
public record AdminClosedDayResponse(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, type = "string", format = "date", example = "2027-01-01")
                LocalDate date,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "Año Nuevo") String description) {

    static AdminClosedDayResponse of(ClosedDay closedDay) {
        return new AdminClosedDayResponse(closedDay.id(), closedDay.date(), closedDay.description());
    }
}
