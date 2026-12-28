package ec.edu.uce.hospitaldia.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ec.edu.uce.hospitaldia.catalog.application.CatalogQueries;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CatalogProfessionalUserBridgeTests {

    @Test
    void returnsTheUserOfTheProfessionalFromCatalog() {
        UUID professionalId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        CatalogQueries catalogQueries = mock(CatalogQueries.class);
        when(catalogQueries.userIdOfProfessional(professionalId)).thenReturn(Optional.of(userId));
        CatalogProfessionalUserBridge bridge = new CatalogProfessionalUserBridge(catalogQueries);

        assertThat(bridge.userIdOf(professionalId)).contains(userId);
        assertThat(bridge.userIdOf(UUID.randomUUID())).isEmpty();
    }

    @Test
    void returnsTheProfessionalOfTheUserFromCatalog() {
        UUID userId = UUID.randomUUID();
        UUID professionalId = UUID.randomUUID();
        CatalogQueries catalogQueries = mock(CatalogQueries.class);
        when(catalogQueries.professionalIdOfUser(userId)).thenReturn(Optional.of(professionalId));
        CatalogProfessionalUserBridge bridge = new CatalogProfessionalUserBridge(catalogQueries);

        assertThat(bridge.professionalIdOf(userId)).contains(professionalId);
        assertThat(bridge.professionalIdOf(UUID.randomUUID())).isEmpty();
    }
}