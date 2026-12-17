package ec.edu.uce.hospitaldia.shared.webhook;

/** Output port that records processed webhook events for idempotency. */
public interface WebhookEventRegistry {

    /**
     * Records the event if it was not recorded before.
     *
     * @param providerEventId the provider-prefixed id, {@code "<provider>:<eventId>"}
     * @param eventType the provider's event type
     * @return {@code true} if the event is new, {@code false} if it was already recorded
     */
    boolean recordIfNew(String providerEventId, String eventType);
}
