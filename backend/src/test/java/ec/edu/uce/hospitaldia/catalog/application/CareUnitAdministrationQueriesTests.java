package ec.edu.uce.hospitaldia.catalog.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ec.edu.uce.hospitaldia.catalog.domain.CareUnit;
import ec.edu.uce.hospitaldia.catalog.domain.ServiceTariff;
import ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CareUnitAdministrationQueriesTests {

    private final InMemoryCatalogRepository repository = new InMemoryCatalogRepository();
    private final CareUnitAdministrationQueries queries = new CareUnitAdministrationQueries(repository);

    @Test
    void pagesIncludeInactiveUnitsAndTheirTariff() {
        add("Psicología", true);
        CareUnit inactive = add("Medicina General", false);
        add("Odontología", true);

        CareUnitPage first = queries.careUnits(0, 2);
        CareUnitPage second = queries.careUnits(1, 2);

        assertThat(first.items()).extracting(CareUnitDetails::name).containsExactly("Medicina General", "Odontología");
        assertThat(first.items().get(0)).isEqualTo(new CareUnitDetails(inactive.id(), "Medicina General", "Consulta",
                "MEDICAL", false, Optional.of(new ConfiguredTariff(1500, "USD"))));
        assertThat(first.totalItems()).isEqualTo(3);
        assertThat(second.items()).extracting(CareUnitDetails::name).containsExactly("Psicología");
    }

    @ParameterizedTest
    @CsvSource({"-1, 10", "0, 0", "0, 51"})
    void pagesOutOfRangeAreRejected(int page, int size) {
        assertThatThrownBy(() -> queries.careUnits(page, size)).isInstanceOf(InvalidPageRequestException.class);
    }

    @Test
    void unknownCareUnitIsNotFound() {
        assertThatThrownBy(() -> queries.careUnit(UUID.randomUUID())).isInstanceOf(ResourceNotFoundException.class);
    }

    private CareUnit add(String name, boolean active) {
        return repository.add(new CareUnit(UUID.randomUUID(), name, "Consulta", "MEDICAL", active,
                Optional.of(new ServiceTariff(1500, "USD"))));
    }
}
