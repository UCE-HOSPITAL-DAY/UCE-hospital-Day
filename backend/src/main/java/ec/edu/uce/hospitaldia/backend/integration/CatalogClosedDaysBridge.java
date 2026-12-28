package ec.edu.uce.hospitaldia.backend.integration;

import ec.edu.uce.hospitaldia.catalog.application.CatalogQueries;
import ec.edu.uce.hospitaldia.scheduling.application.ClosedDaysReader;
import java.time.LocalDate;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * Connects Scheduling to the institutional closed days of Catalog (DP-136) without either bounded
 * context depending on the other. It replaces the temporary NoClosedDays adapter of DP-122.
 */
@Component
class CatalogClosedDaysBridge implements ClosedDaysReader {

    private final CatalogQueries catalogQueries;

    CatalogClosedDaysBridge(CatalogQueries catalogQueries) {
        this.catalogQueries = catalogQueries;
    }

    @Override
    public Set<LocalDate> closedDatesBetween(LocalDate from, LocalDate to) {
        return catalogQueries.closedDatesBetween(from, to);
    }
}
