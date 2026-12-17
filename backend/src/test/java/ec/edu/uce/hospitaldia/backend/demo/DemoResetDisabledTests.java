package ec.edu.uce.hospitaldia.backend.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ec.edu.uce.hospitaldia.audit.domain.AuditEntry;
import ec.edu.uce.hospitaldia.backend.BackendApplication;
import ec.edu.uce.hospitaldia.backend.demo.DemoResetTests.RecordingAuditRecorder;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.web.server.ResponseStatusException;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * DP-195: outside demo environments the flag demo.reset.enabled is not set (the prod and test
 * profiles never define it), so the reset must be rejected without changing any data.
 */
@JdbcTest(properties = {
        "spring.flyway.enabled=true",
        "spring.flyway.locations=classpath:db/migration,classpath:db/demo"})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ContextConfiguration(classes = BackendApplication.class)
@Import({DemoReset.class, DemoResetTests.TestBeans.class})
@ActiveProfiles("test")
@Testcontainers
class DemoResetDisabledTests {

    private static final UUID ANDREA = UUID.fromString("00000000-0000-4000-8000-000000000201");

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
    void withoutTheDemoFlagTheResetIsRejectedAndNoDataChanges() {
        jdbc.sql("UPDATE catalog.professionals SET active = FALSE WHERE id = ?").param(ANDREA).update();

        assertThatThrownBy(() -> demoReset.reset("admin-subject"))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN));

        assertThat(jdbc.sql("SELECT active FROM catalog.professionals WHERE id = ?")
                .param(ANDREA).query(Boolean.class).single()).isFalse();
        assertThat(auditRecorder.entries).singleElement().satisfies(entry -> {
            assertThat(entry.eventType()).isEqualTo("DEMO_RESET");
            assertThat(entry.actorId()).isEqualTo("admin-subject");
            assertThat(entry.result()).isEqualTo(AuditEntry.Result.FAILURE);
        });
    }
}