package ec.edu.uce.hospitaldia.shared.webhook.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Integration tests for {@link JdbcWebhookEventRegistry} against PostgreSQL 15 in a container.
 * Flyway applies every versioned migration, including {@code payment.webhook_events}.
 */
@JdbcTest(properties = "spring.flyway.enabled=true")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ContextConfiguration(classes = BackendApplication.class)
@Import(JdbcWebhookEventRegistry.class)
@ActiveProfiles("test")
@Testcontainers
class JdbcWebhookEventRegistryTests {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:15-alpine");

    @Autowired
    private JdbcWebhookEventRegistry registry;

    @Test
    void firstRecordIsNew() {
        assertThat(registry.recordIfNew("test-provider:evt_new", "test.event")).isTrue();
    }

    @Test
    void sameIdAgainIsDuplicate() {
        registry.recordIfNew("test-provider:evt_dup", "test.event");

        assertThat(registry.recordIfNew("test-provider:evt_dup", "test.event")).isFalse();
    }

    @Test
    void sameEventIdFromAnotherProviderIsNew() {
        registry.recordIfNew("stripe:evt_shared", "test.event");

        assertThat(registry.recordIfNew("n8n:evt_shared", "test.event")).isTrue();
    }
}
