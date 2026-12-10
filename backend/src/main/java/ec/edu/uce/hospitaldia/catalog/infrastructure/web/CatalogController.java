package ec.edu.uce.hospitaldia.catalog.infrastructure.web;

import ec.edu.uce.hospitaldia.catalog.application.CareUnitSummary;
import ec.edu.uce.hospitaldia.catalog.application.CatalogQueries;
import ec.edu.uce.hospitaldia.catalog.application.ProfessionalSummary;
import java.util.List;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Read-only REST adapter for the healthcare catalog (DP-104).
 *
 * <p>The unit listing is public, so visitors can browse it before signing in. The professionals of
 * a unit need the PATIENT role. Both endpoints return only active records, as decided by
 * {@link CatalogQueries}; an inactive or unknown unit answers {@code 404}.
 */
@RestController
@RequestMapping("/api/v1/units")
public class CatalogController {

    private final CatalogQueries catalogQueries;

    public CatalogController(CatalogQueries catalogQueries) {
        this.catalogQueries = catalogQueries;
    }

    @GetMapping
    public List<CareUnitSummary> units() {
        return catalogQueries.activeCareUnits();
    }

    @GetMapping("/{careUnitId}/professionals")
    @PreAuthorize("hasRole('PATIENT')")
    public List<ProfessionalSummary> professionals(@PathVariable UUID careUnitId) {
        return catalogQueries.activeProfessionalsOf(careUnitId);
    }
}
