package ec.edu.uce.hospitaldia.catalog.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.Map;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Checks the constraints that the V4 and V10 migrations put on {@code catalog.care_units} and
 * {@code catalog.professionals}.
 */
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

    @Test
    void careUnitsAreStoredWithAndWithoutTariff() {
        UUID priced = insertCareUnitWithTariff(1500L, "USD");
        UUID unpriced = insertCareUnit("Psicología");

        assertThat(tariffOf(jdbc, priced))
                .containsEntry("demo_tariff_minor", 1500L)
                .containsEntry("demo_tariff_currency", "USD");
        assertThat(tariffOf(jdbc, unpriced))
                .containsEntry("demo_tariff_minor", null)
                .containsEntry("demo_tariff_currency", null);
    }

    @ParameterizedTest
    @ValueSource(longs = {0, -1})
    void zeroOrNegativeTariffIsRejected(long amountMinor) {
        assertThatThrownBy(() -> insertCareUnitWithTariff(amountMinor, "USD"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_care_units_demo_tariff_minor");
    }

    @ParameterizedTest
    @ValueSource(strings = {"EUR", "usd", "US", ""})
    void currencyOtherThanUsdIsRejected(String currency) {
        assertThatThrownBy(() -> insertCareUnitWithTariff(1500L, currency))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_care_units_demo_tariff_currency");
    }

    @Test
    void currencyLongerThanThreeCharactersIsRejected() {
        assertThatThrownBy(() -> insertCareUnitWithTariff(1500L, "USDX"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("character(3)");
    }

    @ParameterizedTest
    @CsvSource({"1500,", ",USD"})
    void tariffWithOnlyOneColumnIsRejected(Long amountMinor, String currency) {
        assertThatThrownBy(() -> insertCareUnitWithTariff(amountMinor, currency))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_care_units_demo_tariff_complete");
    }

    /** Uses its own database, so that a row can be inserted before V10 runs. */
    @Test
    void existingCareUnitsKeepTheirDataAndHaveNoTariffAfterV10() throws SQLException {
        try (Connection connection = postgres.createConnection("");
                Statement statement = connection.createStatement()) {
            statement.execute("CREATE DATABASE tariff_upgrade");
        }
        String url = "jdbc:postgresql://" + postgres.getHost() + ":" + postgres.getFirstMappedPort() + "/tariff_upgrade";
        DriverManagerDataSource database =
                new DriverManagerDataSource(url, postgres.getUsername(), postgres.getPassword());
        JdbcClient upgraded = JdbcClient.create(database);
        UUID id = UUID.randomUUID();

        Flyway.configure().dataSource(database).target("9").load().migrate();
        upgraded.sql("""
                INSERT INTO catalog.care_units (id, name, description, type, active)
                VALUES (:id, 'Nutrición', 'Consulta nutricional', 'NUTRITION', FALSE)
                """).param("id", id).update();
        Map<String, Object> before = careUnit(upgraded, id);
        Flyway.configure().dataSource(database).target("10").load().migrate();

        assertThat(careUnit(upgraded, id)).isEqualTo(before);
        assertThat(tariffOf(upgraded, id))
                .containsEntry("demo_tariff_minor", null)
                .containsEntry("demo_tariff_currency", null);
    }

    private static Map<String, Object> careUnit(JdbcClient client, UUID id) {
        return client.sql("SELECT id, name, description, type, active FROM catalog.care_units WHERE id = :id")
                .param("id", id).query().singleRow();
    }

    private static Map<String, Object> tariffOf(JdbcClient client, UUID id) {
        return client.sql("SELECT demo_tariff_minor, demo_tariff_currency FROM catalog.care_units WHERE id = :id")
                .param("id", id).query().singleRow();
    }

    private UUID insertCareUnitWithTariff(Long amountMinor, String currency) {
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO catalog.care_units (id, name, type, demo_tariff_minor, demo_tariff_currency)
                VALUES (:id, 'Medicina General', 'CONSULTATION', :amountMinor, :currency)
                """)
                .param("id", id).param("amountMinor", amountMinor, Types.BIGINT)
                .param("currency", currency, Types.CHAR)
                .update();
        return id;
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
