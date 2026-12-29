package ec.edu.uce.hospitaldia.catalog.infrastructure.web;

import ec.edu.uce.hospitaldia.catalog.application.CareUnitDetails;
import ec.edu.uce.hospitaldia.catalog.application.ConfiguredTariff;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

/** Care unit as the administrator sees it. */
public record AdminCareUnitResponse(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String name,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String description,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String type,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean active,
        @Schema(description = "null when the unit has no tariff configured") ConfiguredTariff tariff) {

    static AdminCareUnitResponse of(CareUnitDetails unit) {
        return new AdminCareUnitResponse(unit.id(), unit.name(), unit.description(), unit.type(), unit.active(),
                unit.tariff().orElse(null));
    }
}
