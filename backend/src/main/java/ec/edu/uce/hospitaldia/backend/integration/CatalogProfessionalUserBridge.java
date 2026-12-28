package ec.edu.uce.hospitaldia.backend.integration;

import ec.edu.uce.hospitaldia.catalog.application.CatalogQueries;
import ec.edu.uce.hospitaldia.scheduling.application.ProfessionalUserQuery;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Connects Scheduling to the public Catalog queries without either bounded context depending on
 * the other, as HexagonalArchitectureTest requires.
 */
@Component
class CatalogProfessionalUserBridge implements ProfessionalUserQuery {

    private final CatalogQueries catalogQueries;

    CatalogProfessionalUserBridge(CatalogQueries catalogQueries) {
        this.catalogQueries = catalogQueries;
    }

    @Override
    public Optional<UUID> userIdOf(UUID professionalId) {
        return catalogQueries.userIdOfProfessional(professionalId);
    }

    @Override
    public Optional<UUID> professionalIdOf(UUID userId) {
        return catalogQueries.professionalIdOfUser(userId);
    }
}