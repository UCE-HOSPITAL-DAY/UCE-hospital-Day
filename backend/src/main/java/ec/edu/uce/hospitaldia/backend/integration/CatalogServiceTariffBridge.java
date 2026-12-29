package ec.edu.uce.hospitaldia.backend.integration;

import ec.edu.uce.hospitaldia.catalog.application.CatalogQueries;
import ec.edu.uce.hospitaldia.scheduling.application.ServiceTariffQuery;
import ec.edu.uce.hospitaldia.scheduling.domain.PriceSnapshot;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Connects Scheduling to the tariffs configured in Catalog (DP-164) without either bounded context
 * depending on the other. It replaces the temporary NoServiceTariffs adapter of DP-140.
 */
@Component
class CatalogServiceTariffBridge implements ServiceTariffQuery {

    private final CatalogQueries catalogQueries;

    CatalogServiceTariffBridge(CatalogQueries catalogQueries) {
        this.catalogQueries = catalogQueries;
    }

    @Override
    public Optional<PriceSnapshot> tariffOf(UUID careUnitId) {
        return catalogQueries.serviceTariffOf(careUnitId)
                .map(tariff -> new PriceSnapshot(tariff.amountMinor(), tariff.currency()));
    }
}
