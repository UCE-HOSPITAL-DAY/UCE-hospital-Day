package ec.edu.uce.hospitaldia.backend.integration;

import ec.edu.uce.hospitaldia.catalog.application.CatalogQueries;
import ec.edu.uce.hospitaldia.scheduling.application.ProfessionalScheduleReader;
import ec.edu.uce.hospitaldia.scheduling.domain.WorkingHours;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Connects Scheduling to the public Catalog queries (DP-130) without either bounded context
 * depending on the other, as HexagonalArchitectureTest requires. It only translates Catalog's
 * schedule entries into Scheduling's working hours.
 */
@Component
class CatalogScheduleBridge implements ProfessionalScheduleReader {

    private final CatalogQueries catalogQueries;

    CatalogScheduleBridge(CatalogQueries catalogQueries) {
        this.catalogQueries = catalogQueries;
    }

    @Override
    public List<WorkingHours> weeklyScheduleOf(UUID professionalId) {
        return catalogQueries.weeklyScheduleOf(professionalId).stream()
                .map(entry -> new WorkingHours(entry.day(), entry.start(), entry.end()))
                .toList();
    }
}