package ec.edu.uce.hospitaldia.payment.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import ec.edu.uce.hospitaldia.payment.application.ProcessPaymentWebhook;
import ec.edu.uce.hospitaldia.shared.webhook.HmacSha256SignatureVerifier;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** DP-235: receives signed Stripe events without an access token and records them on PostgreSQL 15. */
@SpringBootTest(
        classes = BackendApplication.class,
        properties = {"spring.flyway.enabled=true", "stripe.webhook-secret=whsec_test"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext
@Testcontainers
@ExtendWith(OutputCaptureExtension.class)
class StripeWebhookControllerTests {

    private static final String PATH = "/api/v1/webhooks/stripe";
    private static final String SECRET = "whsec_test";
    private static final byte[] EVENT = utf8(
            "{ \"id\": \"evt_1\",\n  \"object\": \"event\", \"type\": \"checkout.session.completed\", \"note\": \"ñ\" }");

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:15-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcClient jdbc;

    @MockitoSpyBean
    private ProcessPaymentWebhook processPaymentWebhook;

    /** One value per test, so that it never signs and sends with different seconds. */
    private long now;

    @BeforeEach
    void noEvents() {
        now = Instant.now().getEpochSecond();
        jdbc.sql("TRUNCATE payment.webhook_events").update();
    }

    @Test
    void aSignedEventIsRecordedAndHandedOver() throws Exception {
        send(EVENT, header(now, sign(SECRET, now, EVENT))).andExpect(status().isOk());

        assertThat(recordedEvents()).containsExactly("stripe:evt_1 checkout.session.completed");
        verify(processPaymentWebhook).process(argThat(event ->
                event.id().equals("evt_1") && Arrays.equals(event.rawBody(), EVENT)));
    }

    @Test
    void aRepeatedEventIsProcessedOnce() throws Exception {
        for (int delivery = 0; delivery < 2; delivery++) {
            send(EVENT, header(now, sign(SECRET, now, EVENT))).andExpect(status().isOk());
        }

        assertThat(recordedEvents()).hasSize(1);
        verify(processPaymentWebhook, times(1)).process(any());
    }

    @Test
    void aMissingSignatureOrBodyIsRejected() throws Exception {
        assertRejected(mockMvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(EVENT)));
        assertRejected(mockMvc.perform(post(PATH).header("Stripe-Signature", "t=1,v1=00")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "not-a-signature", "t", "t=abc,v1=00", "t=", "v1=00", "t=1,v1", ",,,"})
    void aMalformedSignatureIsRejected(String signature) throws Exception {
        assertRejected(send(EVENT, signature));
    }

    @Test
    void aSignatureMadeWithAnotherSecretIsRejected() throws Exception {
        assertRejected(send(EVENT, header(now, sign("whsec_other", now, EVENT))));
        assertRejected(send(EVENT, "t=" + now + ",v1="));
        assertRejected(send(EVENT, "t=" + now));
    }

    @Test
    void anOldSignatureIsRejected() throws Exception {
        long old = now - 301;

        assertRejected(send(EVENT, header(old, sign(SECRET, old, EVENT))));
        // Changing only the timestamp does not renew the signature.
        assertRejected(send(EVENT, header(now, sign(SECRET, old, EVENT))));
    }

    @Test
    void aSignatureInsideTheToleranceIsAccepted() throws Exception {
        long recent = now - 240;

        send(EVENT, header(recent, sign(SECRET, recent, EVENT))).andExpect(status().isOk());
    }

    @Test
    void aBodyChangedAfterSigningIsRejected() throws Exception {
        String signature = header(now, sign(SECRET, now, EVENT));

        assertRejected(send(utf8(new String(EVENT, StandardCharsets.UTF_8).replace("evt_1", "evt_2")), signature));
        // The same JSON with other whitespace is not the body that was signed.
        assertRejected(send(utf8(new String(EVENT, StandardCharsets.UTF_8).replace("\n", "")), signature));
    }

    @Test
    void aBodyThatIsNotUtf8IsRejected() throws Exception {
        byte[] signed = utf8("{\"id\":\"evt_1\",\"type\":\"a\uFFFD\"}");
        byte[] sent = "{\"id\":\"evt_1\",\"type\":\"a\u00FF\"}".getBytes(StandardCharsets.ISO_8859_1);

        assertRejected(send(sent, header(now, sign(SECRET, now, signed))));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "private-body", "{", "[]", "null", "{}",
        "{\"id\": \"evt_1\"}", "{\"type\": \"checkout.session.completed\"}",
        "{\"id\": 1, \"type\": \"a\"}", "{\"id\": \"evt_1\", \"type\": null}", "{\"id\": \" \", \"type\": \"a\"}"
    })
    void aSignedBodyThatIsNotAnEventIsMalformed(String body) throws Exception {
        assertRejected(send(utf8(body), header(now, sign(SECRET, now, utf8(body)))))
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"))
                .andExpect(jsonPath("$.message").value("The request body is not a valid Stripe event."))
                .andExpect(jsonPath("$.path").value(PATH));
    }

    @Test
    void theLogsHoldNoSecretSignatureOrBody(CapturedOutput output) throws Exception {
        String signature = sign(SECRET, now, EVENT);
        byte[] notJson = utf8("private-body");

        send(EVENT, header(now, signature));
        send(notJson, header(now, signature));
        send(notJson, header(now, sign(SECRET, now, notJson)));

        assertThat(output.getAll()).doesNotContain(SECRET, signature, "private-body", "evt_1");
    }

    private ResultActions send(byte[] body, String signature) throws Exception {
        return mockMvc.perform(post(PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .header("Stripe-Signature", signature)
                .content(body));
    }

    private ResultActions assertRejected(ResultActions result) throws Exception {
        result.andExpect(status().isBadRequest());
        assertThat(recordedEvents()).isEmpty();
        verify(processPaymentWebhook, never()).process(any());
        return result;
    }

    private List<String> recordedEvents() {
        return jdbc.sql("SELECT provider_event_id || ' ' || event_type FROM payment.webhook_events")
                .query(String.class)
                .list();
    }

    /** Signs as Stripe does: HMAC-SHA256 of "timestamp.body", computed here without the Stripe SDK. */
    private static String sign(String secret, long timestamp, byte[] body) {
        byte[] payload = utf8(timestamp + "." + new String(body, StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(new HmacSha256SignatureVerifier(secret, "unused").sign(payload));
    }

    private static String header(long timestamp, String signature) {
        return "t=" + timestamp + ",v1=" + signature;
    }

    private static byte[] utf8(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }
}
