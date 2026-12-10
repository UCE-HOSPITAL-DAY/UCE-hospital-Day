package ec.edu.uce.hospitaldia.catalog.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Checks the constraints that the V4 migration puts on {@code catalog.care_units} and {@code catalog.professionals}. */
@JdbcTest(properties = "spring.flyway.enabled=true")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ContextConfiguration(classes = BackendApplication.class)
@ActiveProfiles("test")
@Testcontainers
class CatalogMigrationTests {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:15-alpine");

    @Autowired
    private JdbcClient jdbc;

    @Test
    void careUnitsAreActiveByDefaultAndNamesAreUnique() {
        UUID id = insertCareUnit("Medicina General");

        Boolean active = jdbc.sql("SELECT active FROM catalog.care_units WHERE id = :id")
                .param("id", id).query(Boolean.class).single();

        assertThat(active).isTrue();
        assertThatThrownBy(() -> insertCareUnit("Medicina General"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uk_care_units_name");
    }

    @Test
    void professionalMustReferenceAnExistingCareUnit() {
        assertThatThrownBy(() -> insertProfessional(UUID.randomUUID(), UUID.randomUUID()))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_professionals_care_unit");
    }

    @Test
    void aUserCanBeProfessionalOnlyOnce() {
        UUID careUnit = insertCareUnit("Odontología");
        UUID user = UUID.randomUUID();
        insertProfessional(careUnit, user);

        assertThatThrownBy(() -> insertProfessional(careUnit, user))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uk_professionals_user_id");
    }

    private UUID insertCareUnit(String name) {
        UUID id = UUID.randomUUID();
        jdbc.sql("INSERT INTO catalog.care_units (id, name, type) VALUES (:id, :name, 'CONSULTATION')")
                .param("id", id).param("name", name).update();
        return id;
    }

    private void insertProfessional(UUID careUnitId, UUID userId) {
        jdbc.sql("""
                INSERT INTO catalog.professionals (id, user_id, care_unit_id, display_name)
                VALUES (:id, :userId, :careUnitId, 'Dra. Ana Torres')
                """)
                .param("id", UUID.randomUUID()).param("userId", userId).param("careUnitId", careUnitId)
                .update();
    }
}
