package ec.edu.uce.hospitaldia.payment.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.stripe.StripeClient;
import com.sun.net.httpserver.HttpServer;
import ec.edu.uce.hospitaldia.payment.application.RefundablePayment;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

/** Checks the requests sent to Stripe against a local HTTP server. Stripe itself is never called. */
@ExtendWith(OutputCaptureExtension.class)
class StripeRefundGatewayTests {

    private static final RefundablePayment PAYMENT =
            new RefundablePayment(UUID.randomUUID(), UUID.randomUUID(), "cs_test_1");

    private final List<Request> requests = new CopyOnWriteArrayList<>();
    private int refundStatus = 200;
    private String refundBody = """
            {"id": "re_1", "object": "refund", "status": "succeeded"}""";
    private HttpServer server;
    private StripeRefundGateway gateway;

    private record Request(String method, String path, String idempotencyKey, String body) {}

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            String path = exchange.getRequestURI().getPath();
            requests.add(new Request(exchange.getRequestMethod(), path,
                    exchange.getRequestHeaders().getFirst("Idempotency-Key"),
                    new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)));
            boolean session = path.startsWith("/v1/checkout/sessions/");
            String body = session
                    ? """
                      {"id": "cs_test_1", "object": "checkout.session", "payment_intent": "pi_test_1"}"""
                    : refundBody;
            byte[] response = body.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(session ? 200 : refundStatus, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        server.start();
        StripeClient client = StripeClient.builder()
                .setApiKey("example_key")
                .setApiBase("http://" + server.getAddress().getHostString() + ":" + server.getAddress().getPort())
                .setMaxNetworkRetries(0)
                .build();
        gateway = new StripeRefundGateway(Optional.of(client));
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void refundsThePaymentIntentOfTheCheckoutWithOneKeyPerPayment() {
        assertThat(gateway.refund(PAYMENT)).isTrue();

        assertThat(requests).hasSize(2);
        assertThat(requests.get(0).method()).isEqualTo("GET");
        assertThat(requests.get(0).path()).isEqualTo("/v1/checkout/sessions/cs_test_1");
        assertThat(requests.get(1).method()).isEqualTo("POST");
        assertThat(requests.get(1).path()).isEqualTo("/v1/refunds");
        assertThat(requests.get(1).body()).isEqualTo("payment_intent=pi_test_1");
        assertThat(requests.get(1).idempotencyKey()).isEqualTo("refund-" + PAYMENT.id());
    }

    @Test
    void aRetrySendsTheSameIdempotencyKey() {
        gateway.refund(PAYMENT);
        gateway.refund(PAYMENT);

        assertThat(requests.get(3).idempotencyKey()).isEqualTo(requests.get(1).idempotencyKey());
    }

    @Test
    void aFailedRefundIsNotAcceptedAndItsDetailIsNotLogged(CapturedOutput output) {
        refundStatus = 400;
        refundBody = """
                {"error": {"type": "invalid_request_error", "message": "secret-detail"}}""";

        assertThat(gateway.refund(PAYMENT)).isFalse();
        assertThat(output).contains("could not refund payment " + PAYMENT.id()).doesNotContain("secret-detail");
    }

    @Test
    void aRefundThatStripeDidNotAcceptStaysWaiting() {
        refundBody = """
                {"id": "re_1", "object": "refund", "status": "failed"}""";

        assertThat(gateway.refund(PAYMENT)).isFalse();
    }

    @Test
    void withoutASecretKeyNothingIsSent() {
        assertThat(new StripeRefundGateway("").refund(PAYMENT)).isFalse();
        assertThat(requests).isEmpty();
    }
}
