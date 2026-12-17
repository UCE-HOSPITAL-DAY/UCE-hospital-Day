package ec.edu.uce.hospitaldia.backend.demo;

import static org.assertj.core.api.Assertions.assertThat;

import ec.edu.uce.hospitaldia.audit.application.AuditRecorder;
import ec.edu.uce.hospitaldia.audit.domain.AuditEntry;
import ec.edu.uce.hospitaldia.backend.BackendApplication;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Integration tests for {@link DemoReset} against PostgreSQL 15 with the demo dataset loaded and the
 * demo flag on. Each test runs in a transaction that is rolled back.
 */
@JdbcTest(properties = {
        "spring.flyway.enabled=true",
        "spring.flyway.locations=classpath:db/migration,classpath:db/demo",
        "demo.reset.enabled=true"})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ContextConfiguration(classes = BackendApplication.class)
@Import({DemoReset.class, DemoResetTests.TestBeans.class})
@ActiveProfiles("test")
@Testcontainers
class DemoResetTests {

    private static final UUID GENERAL_MEDICINE = UUID.fromString("00000000-0000-4000-8000-000000000101");
    private static final UUID ANDREA = UUID.fromString("00000000-0000-4000-8000-000000000201");
    private static final String SOFIA = "sofia.student@uce-demo.test";
    private static final Instant NOW = Instant.parse("2026-12-16T15:00:00Z");

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:15-alpine");

    @Autowired
    private DemoReset demoReset;

    @Autowired
    private RecordingAuditRecorder auditRecorder;

    @Autowired
    private JdbcClient jdbc;

    @BeforeEach
    void clearAuditRecords() {
        auditRecorder.entries.clear();
    }

    @Test
    void resetRestoresTheDemoDataAndWritesASuccessAuditRecord() {
        jdbc.sql("UPDATE catalog.care_units SET name = 'Changed', active = FALSE WHERE id = ?")
                .param(GENERAL_MEDICINE).update();
        jdbc.sql("UPDATE catalog.professionals SET active = FALSE WHERE id = ?").param(ANDREA).update();
        jdbc.sql("UPDATE identity.student_roster SET active = FALSE WHERE email = ?").param(SOFIA).update();

        demoReset.reset("admin-subject");

        assertThat(jdbc.sql("SELECT name FROM catalog.care_units WHERE id = ? AND active")
                .param(GENERAL_MEDICINE).query(String.class).single()).isEqualTo("Medicina General");
        assertThat(jdbc.sql("SELECT active FROM catalog.professionals WHERE id = ?")
                .param(ANDREA).query(Boolean.class).single()).isTrue();
        assertThat(jdbc.sql("SELECT active FROM identity.student_roster WHERE email = ?")
                .param(SOFIA).query(Boolean.class).single()).isTrue();
        assertThat(auditRecorder.entries).singleElement().satisfies(entry -> {
            assertThat(entry.eventType()).isEqualTo("DEMO_RESET");
            assertThat(entry.actorId()).isEqualTo("admin-subject");
            assertThat(entry.occurredAt()).isEqualTo(NOW);
            assertThat(entry.result()).isEqualTo(AuditEntry.Result.SUCCESS);
        });
    }

    @Test
    void runningTheResetTwiceGivesTheSameResult() {
        demoReset.reset("admin-subject");
        List<Map<String, Object>> afterFirstReset = catalogSnapshot();

        demoReset.reset("admin-subject");

        assertThat(catalogSnapshot()).isEqualTo(afterFirstReset);
        assertThat(auditRecorder.entries).hasSize(2);
    }

    private List<Map<String, Object>> catalogSnapshot() {
        return jdbc.sql("""
                SELECT p.id, p.display_name, p.active, u.name, u.active AS unit_active
                FROM catalog.professionals p JOIN catalog.care_units u ON u.id = p.care_unit_id
                ORDER BY p.id
                """).query().listOfRows();
    }

    @TestConfiguration
    static class TestBeans {

        @Bean
        Clock clock() {
            return Clock.fixed(NOW, ZoneOffset.UTC);
        }

        @Bean
        RecordingAuditRecorder auditRecorder() {
            return new RecordingAuditRecorder();
        }
    }

    /** Test double for the audit port: keeps the records in memory so the test can inspect them. */
    static class RecordingAuditRecorder implements AuditRecorder {

        final List<AuditEntry> entries = new ArrayList<>();

        @Override
        public void record(AuditEntry entry) {
            entries.add(entry);
        }
    }
}