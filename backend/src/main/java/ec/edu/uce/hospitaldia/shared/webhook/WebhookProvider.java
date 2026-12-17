package ec.edu.uce.hospitaldia.shared.webhook;

import java.util.Objects;
import java.util.function.Function;

/**
 * Describes one webhook provider for {@link WebhookReceiver}.
 *
 * @param name short provider name, used as the prefix of the stored event id (for example {@code stripe})
 * @param signatureVerifier checks the provider's signature
 * @param eventParser reads the event id and type from the raw body; called only after the signature is valid
 */
public record WebhookProvider(
        String name, WebhookSignatureVerifier signatureVerifier, Function<byte[], WebhookEvent> eventParser) {

    public WebhookProvider {
        Objects.requireNonNull(name, "name must not be null");
        Objects.requireNonNull(signatureVerifier, "signatureVerifier must not be null");
        Objects.requireNonNull(eventParser, "eventParser must not be null");
        if (name.isBlank() || name.contains(":")) {
            throw new IllegalArgumentException("name must not be blank or contain ':'");
        }
    }
}
