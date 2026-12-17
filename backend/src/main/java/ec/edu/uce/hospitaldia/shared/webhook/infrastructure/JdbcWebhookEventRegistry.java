package ec.edu.uce.hospitaldia.shared.webhook.infrastructure;

import ec.edu.uce.hospitaldia.shared.webhook.WebhookEventRegistry;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** PostgreSQL adapter for {@link WebhookEventRegistry}, backed by {@code payment.webhook_events}. */
@Repository
class JdbcWebhookEventRegistry implements WebhookEventRegistry {

    private static final String INSERT_IF_NEW = """
            INSERT INTO payment.webhook_events (provider_event_id, event_type)
            VALUES (:providerEventId, :eventType)
            ON CONFLICT (provider_event_id) DO NOTHING
            """;

    private final JdbcClient jdbcClient;

    JdbcWebhookEventRegistry(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public boolean recordIfNew(String providerEventId, String eventType) {
        int inserted = jdbcClient.sql(INSERT_IF_NEW)
                .param("providerEventId", providerEventId)
                .param("eventType", eventType)
                .update();
        return inserted == 1;
    }
}
