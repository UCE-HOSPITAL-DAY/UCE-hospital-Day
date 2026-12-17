package ec.edu.uce.hospitaldia.shared.webhook;

import org.springframework.http.HttpHeaders;

/** Checks that an inbound webhook request was signed by its provider. One implementation per provider scheme. */
public interface WebhookSignatureVerifier {

    /**
     * Returns {@code true} only when the request carries a valid signature.
     *
     * @param rawBody the request body exactly as received, never re-serialized
     * @param headers the request headers
     */
    boolean isValid(byte[] rawBody, HttpHeaders headers);
}
