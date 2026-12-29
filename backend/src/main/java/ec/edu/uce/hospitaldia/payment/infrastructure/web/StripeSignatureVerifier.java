package ec.edu.uce.hospitaldia.payment.infrastructure.web;

import com.stripe.exception.SignatureVerificationException;
import com.stripe.net.Webhook;
import ec.edu.uce.hospitaldia.shared.webhook.WebhookSignatureVerifier;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import org.springframework.http.HttpHeaders;

/**
 * Verifies the {@code Stripe-Signature} header with the Stripe SDK (DP-235). A signature older than
 * 300 seconds is rejected, so a captured request cannot be replayed later.
 */
class StripeSignatureVerifier implements WebhookSignatureVerifier {

    static final String SIGNATURE_HEADER = "Stripe-Signature";
    private static final long TOLERANCE_SECONDS = 300;

    private final String secret;

    StripeSignatureVerifier(String secret) {
        if (secret.isBlank()) {
            throw new IllegalArgumentException("secret must not be blank");
        }
        this.secret = secret;
    }

    @Override
    public boolean isValid(byte[] rawBody, HttpHeaders headers) {
        String signature = headers.getFirst(SIGNATURE_HEADER);
        if (rawBody == null || signature == null) {
            return false;
        }
        // The SDK takes text. Bytes that are not UTF-8 would be replaced, so the signature would be
        // checked against a body that was not the one received.
        String payload = new String(rawBody, StandardCharsets.UTF_8);
        if (!Arrays.equals(payload.getBytes(StandardCharsets.UTF_8), rawBody)) {
            return false;
        }
        try {
            return Webhook.Signature.verifyHeader(payload, signature, secret, TOLERANCE_SECONDS);
        } catch (SignatureVerificationException | NumberFormatException | IndexOutOfBoundsException invalid) {
            // The SDK does not wrap the errors of a malformed header, such as "t=abc" or "t".
            return false;
        }
    }
}
