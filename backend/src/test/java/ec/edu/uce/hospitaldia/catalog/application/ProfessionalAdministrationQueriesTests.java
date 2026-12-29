package ec.edu.uce.hospitaldia.catalog.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ec.edu.uce.hospitaldia.catalog.domain.Professional;
import ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ProfessionalAdministrationQueriesTests {

    private final InMemoryCatalogRepository repository = new InMemoryCatalogRepository();
    private final ProfessionalAdministrationQueries queries = new ProfessionalAdministrationQueries(repository);

    @Test
    void pagesIncludeInactiveProfessionalsAndTheirLinkedUser() {
        add("Dr. Luis Vera", true);
        Professional inactive = add("Dra. Ana Torres", false);
        add("Dra. Carla Ruiz", true);

        ProfessionalPage first = queries.professionals(0, 2);
        ProfessionalPage second = queries.professionals(1, 2);

        assertThat(first.items())
                .extracting(ProfessionalDetails::displayName)
                .containsExactly("Dr. Luis Vera", "Dra. Ana Torres");
        assertThat(first.items().get(1)).isEqualTo(new ProfessionalDetails(
                inactive.id(), inactive.userId(), inactive.careUnitId(), "Dra. Ana Torres", false));
        assertThat(first.totalItems()).isEqualTo(3);
        assertThat(second.items()).extracting(ProfessionalDetails::displayName).containsExactly("Dra. Carla Ruiz");
    }

    @ParameterizedTest
    @CsvSource({"-1, 10", "0, 0", "0, 51"})
    void pagesOutOfRangeAreRejected(int page, int size) {
        assertThatThrownBy(() -> queries.professionals(page, size)).isInstanceOf(InvalidPageRequestException.class);
    }

    @Test
    void returnsAProfessionalWhetherActiveOrNot() {
        Professional inactive = add("Dra. Ana Torres", false);

        assertThat(queries.professional(inactive.id()).active()).isFalse();
    }

    @Test
    void unknownProfessionalIsNotFound() {
        assertThatThrownBy(() -> queries.professional(UUID.randomUUID())).isInstanceOf(ResourceNotFoundException.class);
    }

    private Professional add(String displayName, boolean active) {
        return repository.add(new Professional(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), displayName,
                active));
    }
}
