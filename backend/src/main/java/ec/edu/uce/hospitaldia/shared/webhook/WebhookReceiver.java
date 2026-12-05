package ec.edu.uce.hospitaldia.shared.webhook;

import java.util.Objects;
import java.util.function.Consumer;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Receives inbound webhooks: verifies the signature, records the event id and calls the handler
 * only for new events. It holds no business logic; the handler supplied by each module does.
 *
 * <p>Event ids are stored as {@code "<provider>:<eventId>"} so ids from different providers never
 * collide. Recording and handling run in one transaction: if the handler fails, the event is not
 * recorded and the provider can retry it.
 */
@Service
public class WebhookReceiver {

    private final WebhookEventRegistry eventRegistry;

    public WebhookReceiver(WebhookEventRegistry eventRegistry) {
        this.eventRegistry = eventRegistry;
    }

    @Transactional
    public WebhookReceiptResult receive(
            WebhookProvider provider, byte[] rawBody, HttpHeaders headers, Consumer<WebhookEvent> handler) {
        Objects.requireNonNull(provider, "provider must not be null");
        Objects.requireNonNull(headers, "headers must not be null");
        Objects.requireNonNull(handler, "handler must not be null");

        if (rawBody == null || !provider.signatureVerifier().isValid(rawBody, headers)) {
            return WebhookReceiptResult.INVALID_SIGNATURE;
        }

        WebhookEvent event = provider.eventParser().apply(rawBody);
        String providerEventId = provider.name() + ":" + event.id();
        if (!eventRegistry.recordIfNew(providerEventId, event.type())) {
            return WebhookReceiptResult.DUPLICATE;
        }

        handler.accept(event);
        return WebhookReceiptResult.ACCEPTED;
    }
}
