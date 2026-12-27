package ec.edu.uce.hospitaldia.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ec.edu.uce.hospitaldia.catalog.application.CatalogQueries;
import ec.edu.uce.hospitaldia.catalog.application.ProfessionalSummary;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CatalogProfessionalAssignmentBridgeTests {

    @Test
    void onlyTheActiveProfessionalsOfTheCareUnitBelongToIt() {
        UUID careUnitId = UUID.randomUUID();
        UUID professionalId = UUID.randomUUID();
        CatalogQueries catalogQueries = mock(CatalogQueries.class);
        when(catalogQueries.activeProfessionalsOf(careUnitId)).thenReturn(
                List.of(new ProfessionalSummary(professionalId, careUnitId, "Dra. Ana Torres")));
        CatalogProfessionalAssignmentBridge bridge = new CatalogProfessionalAssignmentBridge(catalogQueries);

        assertThat(bridge.isActiveIn(professionalId, careUnitId)).isTrue();
        assertThat(bridge.isActiveIn(UUID.randomUUID(), careUnitId)).isFalse();
    }
}
