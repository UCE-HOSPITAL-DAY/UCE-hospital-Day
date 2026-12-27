package ec.edu.uce.hospitaldia.backend.integration;

import ec.edu.uce.hospitaldia.catalog.application.CatalogQueries;
import ec.edu.uce.hospitaldia.scheduling.application.ProfessionalAssignmentQuery;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Connects Scheduling to the public Catalog queries (DP-142) without either bounded context
 * depending on the other, as HexagonalArchitectureTest requires.
 */
@Component
class CatalogProfessionalAssignmentBridge implements ProfessionalAssignmentQuery {

    private final CatalogQueries catalogQueries;

    CatalogProfessionalAssignmentBridge(CatalogQueries catalogQueries) {
        this.catalogQueries = catalogQueries;
    }

    @Override
    public boolean isActiveIn(UUID professionalId, UUID careUnitId) {
        return catalogQueries.activeProfessionalsOf(careUnitId).stream()
                .anyMatch(professional -> professional.id().equals(professionalId));
    }
}
