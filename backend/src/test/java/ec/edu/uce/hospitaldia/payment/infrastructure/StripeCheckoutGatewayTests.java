package ec.edu.uce.hospitaldia.payment.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.stripe.StripeClient;
import com.sun.net.httpserver.HttpServer;
import ec.edu.uce.hospitaldia.payment.application.CheckoutGateway.GatewaySession;
import ec.edu.uce.hospitaldia.payment.application.PaymentGatewayException;
import ec.edu.uce.hospitaldia.payment.application.PaymentGatewayUnavailableException;
import ec.edu.uce.hospitaldia.payment.application.PendingPayment;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

/** Checks the request sent to Stripe against a local HTTP server. Stripe itself is never called. */
@ExtendWith(OutputCaptureExtension.class)
class StripeCheckoutGatewayTests {

    private static final String SUCCESS_URL = "http://localhost:5173/payments/success";
    private static final String CANCEL_URL = "http://localhost:5173/payments/cancel";
    private static final PendingPayment PAYMENT = new PendingPayment(
            UUID.randomUUID(), UUID.randomUUID(), 1500, "USD", Instant.parse("2027-03-01T12:30:00Z"));

    private final List<Request> requests = new CopyOnWriteArrayList<>();
    private int responseStatus = 200;
    private String responseBody = """
            {"id": "cs_test_1", "object": "checkout.session", "url": "https://checkout.example/1"}""";
    private HttpServer server;
    private StripeCheckoutGateway gateway;

    private record Request(String path, String idempotencyKey, Map<String, String> form) {}

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            requests.add(new Request(exchange.getRequestURI().getPath(),
                    exchange.getRequestHeaders().getFirst("Idempotency-Key"), parseForm(body)));
            byte[] response = responseBody.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(responseStatus, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        server.start();
        StripeClient client = StripeClient.builder()
                .setApiKey("example_key")
                .setApiBase("http://" + server.getAddress().getHostString() + ":" + server.getAddress().getPort())
                .setMaxNetworkRetries(0)
                .build();
        gateway = new StripeCheckoutGateway(Optional.of(client), SUCCESS_URL, CANCEL_URL);
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void sendsOnlyThePriceAndOurIdentifiers() {
        assertThat(gateway.openSession(PAYMENT))
                .isEqualTo(new GatewaySession("cs_test_1", "https://checkout.example/1"));

        assertThat(requests).singleElement().satisfies(request -> {
            assertThat(request.path()).isEqualTo("/v1/checkout/sessions");
            // The exact map also proves that neither personal data nor expires_at is sent.
            assertThat(request.form()).containsExactlyInAnyOrderEntriesOf(Map.ofEntries(
                    Map.entry("mode", "payment"),
                    Map.entry("locale", "es"),
                    Map.entry("success_url", SUCCESS_URL),
                    Map.entry("cancel_url", CANCEL_URL),
                    Map.entry("client_reference_id", PAYMENT.appointmentId().toString()),
                    Map.entry("metadata[appointmentId]", PAYMENT.appointmentId().toString()),
                    Map.entry("metadata[paymentId]", PAYMENT.id().toString()),
                    Map.entry("line_items[0][quantity]", "1"),
                    Map.entry("line_items[0][price_data][currency]", "usd"),
                    Map.entry("line_items[0][price_data][unit_amount]", "1500"),
                    Map.entry("line_items[0][price_data][product_data][name]", "Cita médica - Hospital del Día UCE")));
        });
    }

    @Test
    void repeatingTheRequestSendsTheSameIdempotencyKeyAndParameters() {
        gateway.openSession(PAYMENT);
        gateway.openSession(PAYMENT);

        assertThat(requests).hasSize(2);
        assertThat(requests.get(0).idempotencyKey()).isEqualTo("checkout-" + PAYMENT.id());
        assertThat(requests.get(1)).isEqualTo(requests.get(0));
    }

    @Test
    void aStripeErrorIsTranslatedWithoutItsDetail(CapturedOutput output) {
        responseStatus = 401;
        responseBody = """
                {"error": {"type": "invalid_request_error", "message": "Invalid API Key provided: secret-detail"}}""";

        assertThatThrownBy(() -> gateway.openSession(PAYMENT))
                .isInstanceOf(PaymentGatewayException.class)
                .hasNoCause()
                .hasMessageNotContaining("secret-detail");
        assertThat(output).contains("AuthenticationException, status 401").doesNotContain("secret-detail");
    }

    @Test
    void anUnreachableStripeIsAGatewayError() {
        server.stop(0);

        assertThatThrownBy(() -> gateway.openSession(PAYMENT)).isInstanceOf(PaymentGatewayException.class);
    }

    @Test
    void withoutASecretKeyOnlyTheCheckoutFails() {
        StripeCheckoutGateway unconfigured = new StripeCheckoutGateway("", SUCCESS_URL, CANCEL_URL);

        assertThatThrownBy(() -> unconfigured.openSession(PAYMENT))
                .isInstanceOf(PaymentGatewayUnavailableException.class);
    }

    private static Map<String, String> parseForm(String body) {
        return Arrays.stream(body.split("&"))
                .map(pair -> pair.split("=", 2))
                .collect(Collectors.toMap(pair -> decode(pair[0]), pair -> decode(pair[1])));
    }

    private static String decode(String value) {
        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }
}
