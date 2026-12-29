package ec.edu.uce.hospitaldia.catalog.application;

import ec.edu.uce.hospitaldia.catalog.domain.Professional;
import java.util.UUID;

/**
 * Administration view of a professional, active or not. Unlike {@link ProfessionalSummary}, it shows
 * the linked user and the active flag.
 */
public record ProfessionalDetails(UUID id, UUID userId, UUID careUnitId, String displayName, boolean active) {

    static ProfessionalDetails from(Professional professional) {
        return new ProfessionalDetails(professional.id(), professional.userId(), professional.careUnitId(),
                professional.displayName(), professional.active());
    }
}
