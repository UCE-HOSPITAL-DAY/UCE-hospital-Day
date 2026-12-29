package ec.edu.uce.hospitaldia.catalog.infrastructure.web;

import ec.edu.uce.hospitaldia.catalog.application.ProfessionalChanges;
import ec.edu.uce.hospitaldia.catalog.domain.InvalidCatalogDataException;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Optional;
import java.util.UUID;

/**
 * Body to change a professional. Only the fields that are sent change; none of them accepts JSON
 * {@code null}.
 *
 * <p>It is a class with setters because a record cannot tell a missing field from JSON {@code null}:
 * Jackson calls a setter only for the fields in the body, so a missing one stays {@code null} here and
 * JSON {@code null} becomes an empty {@code Optional}.
 */
public class UpdateProfessionalRequest {

    private Optional<UUID> careUnitId;
    private Optional<String> displayName;
    private Optional<Boolean> active;

    @Schema(description = "Moves the professional to another active care unit; past appointments keep theirs")
    public void setCareUnitId(Optional<UUID> careUnitId) {
        this.careUnitId = careUnitId;
    }

    @Schema(maxLength = 200)
    public void setDisplayName(Optional<String> displayName) {
        this.displayName = displayName;
    }

    @Schema(description = "false deactivates the professional and true activates it again")
    public void setActive(Optional<Boolean> active) {
        this.active = active;
    }

    ProfessionalChanges toChanges() {
        return new ProfessionalChanges(
                sentValue(careUnitId, "careUnitId"),
                sentValue(displayName, "displayName"),
                sentValue(active, "active"));
    }

    /** Returns the value, or {@code null} when the field was not sent. */
    private static <T> T sentValue(Optional<T> value, String field) {
        if (value == null) {
            return null;
        }
        return value.orElseThrow(() -> new InvalidCatalogDataException(field + " must not be null"));
    }
}
