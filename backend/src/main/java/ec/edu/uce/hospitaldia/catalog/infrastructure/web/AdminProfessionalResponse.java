package ec.edu.uce.hospitaldia.catalog.infrastructure.web;

import ec.edu.uce.hospitaldia.catalog.application.ProfessionalDetails;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

/** Professional as the administrator sees it. */
public record AdminProfessionalResponse(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Identity user linked to the professional")
                UUID userId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID careUnitId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String displayName,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean active) {

    static AdminProfessionalResponse of(ProfessionalDetails professional) {
        return new AdminProfessionalResponse(professional.id(), professional.userId(), professional.careUnitId(),
                professional.displayName(), professional.active());
    }
}
