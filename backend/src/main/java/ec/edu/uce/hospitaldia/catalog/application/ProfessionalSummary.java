package ec.edu.uce.hospitaldia.catalog.application;

import ec.edu.uce.hospitaldia.catalog.domain.Professional;
import java.util.UUID;

/** Public view of a professional, shared by REST, GraphQL and other consumers. */
public record ProfessionalSummary(UUID id, UUID careUnitId, String displayName) {

    static ProfessionalSummary from(Professional professional) {
        return new ProfessionalSummary(professional.id(), professional.careUnitId(), professional.displayName());
    }
}
