package ec.edu.uce.hospitaldia.shared.webhook;

import org.springframework.http.ResponseEntity;

/** Translates a {@link WebhookReceiptResult} into the HTTP response a webhook controller returns. */
public final class WebhookResponses {

    private WebhookResponses() {}

    /**
     * {@code INVALID_SIGNATURE} gives {@code 400}. {@code DUPLICATE} and {@code ACCEPTED} give
     * {@code 200}, so the provider stops retrying an event that was already processed.
     */
    public static ResponseEntity<Void> toResponse(WebhookReceiptResult result) {
        return switch (result) {
            case INVALID_SIGNATURE -> ResponseEntity.badRequest().build();
            case DUPLICATE, ACCEPTED -> ResponseEntity.ok().build();
        };
    }
}
