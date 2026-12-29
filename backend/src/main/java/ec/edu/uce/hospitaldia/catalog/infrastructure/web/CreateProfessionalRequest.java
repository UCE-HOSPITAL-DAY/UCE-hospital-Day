package ec.edu.uce.hospitaldia.catalog.infrastructure.web;

import ec.edu.uce.hospitaldia.catalog.application.NewProfessional;
import ec.edu.uce.hospitaldia.catalog.domain.InvalidCatalogDataException;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

/** Body to create a professional. The domain checks the display name. */
public record CreateProfessionalRequest(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Identity user linked to the professional")
                UUID userId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Active care unit of the professional")
                UUID careUnitId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 200) String displayName) {

    NewProfessional toNewProfessional() {
        return new NewProfessional(
                required(userId, "userId"), required(careUnitId, "careUnitId"), required(displayName, "displayName"));
    }

    // A missing field is a malformed request (400), not a server error.
    private static <T> T required(T value, String field) {
        if (value == null) {
            throw new InvalidCatalogDataException(field + " is required");
        }
        return value;
    }
}
