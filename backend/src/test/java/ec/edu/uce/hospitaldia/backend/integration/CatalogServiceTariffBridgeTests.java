package ec.edu.uce.hospitaldia.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ec.edu.uce.hospitaldia.catalog.application.CatalogQueries;
import ec.edu.uce.hospitaldia.catalog.application.ConfiguredTariff;
import ec.edu.uce.hospitaldia.scheduling.domain.PriceSnapshot;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CatalogServiceTariffBridgeTests {

    private final UUID careUnitId = UUID.randomUUID();
    private final CatalogQueries catalogQueries = mock(CatalogQueries.class);
    private final CatalogServiceTariffBridge bridge = new CatalogServiceTariffBridge(catalogQueries);

    @Test
    void translatesTheConfiguredTariffIntoAPriceSnapshot() {
        when(catalogQueries.serviceTariffOf(careUnitId)).thenReturn(Optional.of(new ConfiguredTariff(1500, "USD")));

        assertThat(bridge.tariffOf(careUnitId)).contains(new PriceSnapshot(1500, "USD"));
    }

    @Test
    void aCareUnitWithoutTariffHasNoPrice() {
        when(catalogQueries.serviceTariffOf(careUnitId)).thenReturn(Optional.empty());

        assertThat(bridge.tariffOf(careUnitId)).isEmpty();
    }
}
