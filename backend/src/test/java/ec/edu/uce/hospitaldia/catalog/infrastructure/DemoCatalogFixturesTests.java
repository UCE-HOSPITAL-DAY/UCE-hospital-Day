package ec.edu.uce.hospitaldia.catalog.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Checks the synthetic demo catalog (DP-193) against PostgreSQL 15: Flyway loads it from
 * {@code db/demo} after the versioned migrations, and loading it again changes nothing.
 */
@JdbcTest(properties = {
        "spring.flyway.enabled=true",
        "spring.flyway.locations=classpath:db/migration,classpath:db/demo"})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ContextConfiguration(classes = BackendApplication.class)
@ActiveProfiles("test")
@Testcontainers
class DemoCatalogFixturesTests {

    private static final String DEMO_SCRIPT = "db/demo/R__demo_catalog.sql";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:15-alpine");

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private DataSource dataSource;

    @Test
    void demoCatalogMatchesTheDocumentedScenarios() {
        assertThat(count("SELECT count(*) FROM catalog.care_units")).isEqualTo(4L);
        assertThat(count("SELECT count(*) FROM catalog.care_units WHERE active")).isEqualTo(3L);
        assertThat(count("SELECT count(*) FROM catalog.professionals")).isEqualTo(6L);
        assertThat(count("SELECT count(*) FROM catalog.professionals WHERE active")).isEqualTo(5L);
        assertThat(jdbc.sql("SELECT active FROM catalog.care_units WHERE name = 'Nutrición'")
                .query(Boolean.class).single()).isFalse();
    }

    @Test
    void loadingTheDemoCatalogAgainChangesNothing() {
        new ResourceDatabasePopulator(new ClassPathResource(DEMO_SCRIPT)).execute(dataSource);
        new ResourceDatabasePopulator(new ClassPathResource(DEMO_SCRIPT)).execute(dataSource);

        assertThat(count("SELECT count(*) FROM catalog.care_units")).isEqualTo(4L);
        assertThat(count("SELECT count(*) FROM catalog.professionals")).isEqualTo(6L);
    }

    private long count(String sql) {
        return jdbc.sql(sql).query(Long.class).single();
    }
}
