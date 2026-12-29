package ec.edu.uce.hospitaldia.catalog.infrastructure.web;

import ec.edu.uce.hospitaldia.catalog.application.CareUnitChanges;
import ec.edu.uce.hospitaldia.catalog.application.CareUnitChanges.TariffChange;
import ec.edu.uce.hospitaldia.catalog.domain.InvalidCatalogDataException;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Optional;

/**
 * Body to change a care unit. Only the fields that are sent change.
 *
 * <p>It is a class with setters because a record cannot tell a missing field from JSON {@code null}:
 * Jackson calls a setter only for the fields in the body, so a missing one stays {@code null} here and
 * JSON {@code null} becomes an empty {@code Optional}. Only the tariff accepts JSON {@code null}, which
 * removes it.
 */
public class UpdateCareUnitRequest {

    private Optional<String> name;
    private Optional<String> description;
    private Optional<String> type;
    private Optional<Boolean> active;
    private Optional<TariffRequest> tariff;

    @Schema(maxLength = 150)
    public void setName(Optional<String> name) {
        this.name = name;
    }

    @Schema(maxLength = 500)
    public void setDescription(Optional<String> description) {
        this.description = description;
    }

    @Schema(maxLength = 50)
    public void setType(Optional<String> type) {
        this.type = type;
    }

    @Schema(description = "false deactivates the unit and true activates it again")
    public void setActive(Optional<Boolean> active) {
        this.active = active;
    }

    @Schema(description = "Sets or replaces the tariff; send null to remove it, leave it out to keep it")
    public void setTariff(Optional<TariffRequest> tariff) {
        this.tariff = tariff;
    }

    CareUnitChanges toChanges() {
        return new CareUnitChanges(
                sentValue(name, "name"),
                sentValue(description, "description"),
                sentValue(type, "type"),
                sentValue(active, "active"),
                tariff == null ? null : new TariffChange(tariff.map(TariffRequest::toTariff)));
    }

    /** Returns the value, or {@code null} when the field was not sent. */
    private static <T> T sentValue(Optional<T> value, String field) {
        if (value == null) {
            return null;
        }
        return value.orElseThrow(() -> new InvalidCatalogDataException(field + " must not be null"));
    }
}
