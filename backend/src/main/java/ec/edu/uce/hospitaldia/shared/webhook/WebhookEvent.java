package ec.edu.uce.hospitaldia.shared.webhook;

import java.util.Objects;

/**
 * An inbound event after its signature was verified.
 *
 * @param id the provider's event identifier
 * @param type the provider's event type
 * @param rawBody the request body exactly as received
 */
public record WebhookEvent(String id, String type, byte[] rawBody) {

    public WebhookEvent {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(type, "type must not be null");
        Objects.requireNonNull(rawBody, "rawBody must not be null");
        if (id.isBlank() || type.isBlank()) {
            throw new IllegalArgumentException("id and type must not be blank");
        }
    }
}
