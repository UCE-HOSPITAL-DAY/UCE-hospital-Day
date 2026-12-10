package ec.edu.uce.hospitaldia.catalog.infrastructure;

import static ec.edu.uce.hospitaldia.catalog.infrastructure.CatalogFixtures.insertCareUnit;
import static ec.edu.uce.hospitaldia.catalog.infrastructure.CatalogFixtures.insertProfessional;
import static org.assertj.core.api.Assertions.assertThat;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import ec.edu.uce.hospitaldia.catalog.domain.CareUnit;
import ec.edu.uce.hospitaldia.catalog.domain.Professional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Integration tests for {@link JdbcCatalogRepository} against PostgreSQL 15 in a container. Each
 * test runs in a transaction that is rolled back, so its rows do not leak into the others.
 */
@JdbcTest(properties = "spring.flyway.enabled=true")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ContextConfiguration(classes = BackendApplication.class)
@Import(JdbcCatalogRepository.class)
@ActiveProfiles("test")
@Testcontainers
class JdbcCatalogRepositoryTests {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:15-alpine");

    @Autowired
    private JdbcCatalogRepository repository;

    @Autowired
    private JdbcClient jdbc;

    @Test
    void activeCareUnitsAreListedByNameAndInactiveOnesAreSkipped() {
        UUID dental = insertCareUnit(jdbc, "Zz Odontología", true);
        UUID general = insertCareUnit(jdbc, "Zz Medicina General", true);
        UUID closed = insertCareUnit(jdbc, "Zz Cerrada", false);

        assertThat(repository.findActiveCareUnits()).extracting(CareUnit::id)
                .containsSubsequence(general, dental)
                .doesNotContain(closed);
    }

    @Test
    void careUnitCanBeFoundByIdEvenWhenInactive() {
        UUID inactive = insertCareUnit(jdbc, "Zz Cerrada", false);

        assertThat(repository.findCareUnitById(inactive)).get().extracting(CareUnit::active).isEqualTo(false);
        assertThat(repository.findCareUnitById(UUID.randomUUID())).isEmpty();
    }

    @Test
    void activeProfessionalsAreListedByNameForTheirUnitOnly() {
        UUID general = insertCareUnit(jdbc, "Zz Medicina General", true);
        UUID dental = insertCareUnit(jdbc, "Zz Odontología", true);
        UUID vera = insertProfessional(jdbc, general, "Luis Vera", true);
        UUID torres = insertProfessional(jdbc, general, "Ana Torres", true);
        insertProfessional(jdbc, general, "Inactivo", false);
        insertProfessional(jdbc, dental, "Sofía Mena", true);

        assertThat(repository.findActiveProfessionalsByCareUnit(general))
                .extracting(Professional::id)
                .containsExactly(torres, vera);
    }
}
