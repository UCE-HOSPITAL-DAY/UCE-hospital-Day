package ec.edu.uce.hospitaldia.catalog.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ec.edu.uce.hospitaldia.catalog.domain.CareUnit;
import ec.edu.uce.hospitaldia.catalog.domain.Professional;
import ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CatalogQueriesTests {

    private InMemoryCatalogRepository repository;
    private CatalogQueries queries;

    @BeforeEach
    void setUp() {
        repository = new InMemoryCatalogRepository();
        queries = new CatalogQueries(repository);
    }

    @Test
    void activeCareUnitsExcludesInactiveOnes() {
        CareUnit general = repository.add(unit("Medicina General"));
        repository.add(unit("Odontología").deactivate());

        assertThat(queries.activeCareUnits())
                .containsExactly(new CareUnitSummary(general.id(), "Medicina General", "Consulta", "CONSULTATION"));
    }

    @Test
    void activeCareUnitsIsEmptyWhenNothingIsActive() {
        repository.add(unit("Odontología").deactivate());

        assertThat(queries.activeCareUnits()).isEmpty();
    }

    @Test
    void activeProfessionalsOfReturnsOnlyActiveProfessionalsOfThatUnit() {
        CareUnit general = repository.add(unit("Medicina General"));
        CareUnit dental = repository.add(unit("Odontología"));
        Professional ana = repository.add(professional(general, "Dra. Ana Torres"));
        repository.add(professional(general, "Dr. Luis Vera").deactivate());
        repository.add(professional(dental, "Dra. Sofía Mena"));

        assertThat(queries.activeProfessionalsOf(general.id()))
                .containsExactly(new ProfessionalSummary(ana.id(), general.id(), "Dra. Ana Torres"));
    }

    @Test
    void unknownCareUnitIsNotFound() {
        assertThatThrownBy(() -> queries.activeProfessionalsOf(UUID.randomUUID()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void inactiveCareUnitIsNotFoundEvenWhenItHasActiveProfessionals() {
        CareUnit inactive = repository.add(unit("Odontología").deactivate());
        repository.add(professional(inactive, "Dra. Sofía Mena"));

        assertThatThrownBy(() -> queries.activeProfessionalsOf(inactive.id()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    private static CareUnit unit(String name) {
        return new CareUnit(UUID.randomUUID(), name, "Consulta", "CONSULTATION", true);
    }

    private static Professional professional(CareUnit unit, String displayName) {
        return new Professional(UUID.randomUUID(), UUID.randomUUID(), unit.id(), displayName, true);
    }
}
