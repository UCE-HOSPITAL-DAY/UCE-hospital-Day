package ec.edu.uce.hospitaldia.catalog.infrastructure.web;

import ec.edu.uce.hospitaldia.catalog.application.CareUnitCommand;
import ec.edu.uce.hospitaldia.catalog.domain.InvalidCatalogDataException;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Optional;

/** Body to create a care unit. The domain checks the lengths and the tariff. */
public record CreateCareUnitRequest(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 150) String name,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 500, description = "It can be empty")
                String description,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 50, example = "MEDICAL") String type,
        @Schema(description = "Leave it out to create the unit without a tariff") TariffRequest tariff) {

    CareUnitCommand toCommand() {
        return new CareUnitCommand(
                required(name, "name"),
                required(description, "description"),
                required(type, "type"),
                Optional.ofNullable(tariff).map(TariffRequest::toTariff));
    }

    private static String required(String value, String field) {
        if (value == null) {
            throw new InvalidCatalogDataException(field + " is required");
        }
        return value;
    }
}
