package ec.edu.uce.hospitaldia.shared.webhook;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * Test-only webhook endpoint that shows how a provider controller uses {@link WebhookReceiver}.
 * The body is {@code "<eventId> <eventType>"} to keep the test independent of any provider format.
 */
@RestController
class TestProviderWebhookController {

    static final String PATH = "/api/v1/webhooks/test-provider";
    static final String SIGNATURE_HEADER = "X-Test-Signature";
    static final HmacSha256SignatureVerifier VERIFIER =
            new HmacSha256SignatureVerifier("test-provider-secret", SIGNATURE_HEADER);

    private static final WebhookProvider PROVIDER =
            new WebhookProvider("test-provider", VERIFIER, TestProviderWebhookController::parse);

    private final WebhookReceiver receiver;
    private final AtomicInteger handledEvents = new AtomicInteger();
    private final AtomicBoolean failNextHandling = new AtomicBoolean();

    TestProviderWebhookController(WebhookReceiver receiver) {
        this.receiver = receiver;
    }

    @PostMapping(PATH)
    ResponseEntity<Void> receive(@RequestBody byte[] rawBody, @RequestHeader HttpHeaders headers) {
        WebhookReceiptResult result = receiver.receive(PROVIDER, rawBody, headers, event -> {
            if (failNextHandling.getAndSet(false)) {
                throw new IllegalStateException("Simulated handler failure");
            }
            handledEvents.incrementAndGet();
        });
        return WebhookResponses.toResponse(result);
    }

    int handledEvents() {
        return handledEvents.get();
    }

    void failNextHandling() {
        failNextHandling.set(true);
    }

    private static WebhookEvent parse(byte[] rawBody) {
        String[] parts = new String(rawBody, StandardCharsets.UTF_8).trim().split(" ");
        return new WebhookEvent(parts[0], parts[1], rawBody);
    }
}
