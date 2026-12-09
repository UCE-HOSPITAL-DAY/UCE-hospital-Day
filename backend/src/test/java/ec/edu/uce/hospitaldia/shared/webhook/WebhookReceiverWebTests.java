package ec.edu.uce.hospitaldia.shared.webhook;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * End-to-end checks of the webhook foundation through a test-only controller, with PostgreSQL 15
 * in a container and no JWT: webhook routes are public and rely on the provider signature.
 */
@SpringBootTest(classes = BackendApplication.class, properties = "spring.flyway.enabled=true")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers
class WebhookReceiverWebTests {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:15-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TestProviderWebhookController controller;

    @Autowired
    private JdbcClient jdbcClient;

    @Test
    void validSignatureIsAcceptedAndHandledOnce() throws Exception {
        String eventId = newEventId();
        int before = controller.handledEvents();

        mockMvc.perform(signedRequest(eventId)).andExpect(status().isOk());

        assertThat(controller.handledEvents()).isEqualTo(before + 1);
        assertThat(isRecorded(eventId)).isTrue();
    }

    @Test
    void repeatedEventReturns200WithoutHandlingAgain() throws Exception {
        String eventId = newEventId();
        mockMvc.perform(signedRequest(eventId)).andExpect(status().isOk());
        int afterFirst = controller.handledEvents();

        mockMvc.perform(signedRequest(eventId)).andExpect(status().isOk());

        assertThat(controller.handledEvents()).isEqualTo(afterFirst);
    }

    @Test
    void invalidSignatureReturns400() throws Exception {
        String eventId = newEventId();
        int before = controller.handledEvents();

        mockMvc.perform(post(TestProviderWebhookController.PATH)
                        .contentType(MediaType.TEXT_PLAIN)
                        .header(TestProviderWebhookController.SIGNATURE_HEADER, "00ff")
                        .content(body(eventId)))
                .andExpect(status().isBadRequest());

        assertThat(controller.handledEvents()).isEqualTo(before);
        assertThat(isRecorded(eventId)).isFalse();
    }

    @Test
    void missingSignatureReturns400() throws Exception {
        mockMvc.perform(post(TestProviderWebhookController.PATH)
                        .contentType(MediaType.TEXT_PLAIN)
                        .content(body(newEventId())))
                .andExpect(status().isBadRequest());
    }

    @Test
    void failedHandlerDoesNotRecordTheEventSoTheProviderCanRetry() throws Exception {
        String eventId = newEventId();
        controller.failNextHandling();

        // The global exception handler answers the failure with a 500 ApiError body; the
        // transaction is rolled back before that, so the event is not recorded.
        mockMvc.perform(signedRequest(eventId))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"));
        assertThat(isRecorded(eventId)).isFalse();

        int before = controller.handledEvents();
        mockMvc.perform(signedRequest(eventId)).andExpect(status().isOk());
        assertThat(controller.handledEvents()).isEqualTo(before + 1);
    }

    private static MockHttpServletRequestBuilder signedRequest(String eventId) {
        byte[] body = body(eventId);
        String signature = HexFormat.of().formatHex(TestProviderWebhookController.VERIFIER.sign(body));
        return post(TestProviderWebhookController.PATH)
                .contentType(MediaType.TEXT_PLAIN)
                .header(TestProviderWebhookController.SIGNATURE_HEADER, signature)
                .content(body);
    }

    private static byte[] body(String eventId) {
        return (eventId + " test.event").getBytes(StandardCharsets.UTF_8);
    }

    private static String newEventId() {
        return "evt_" + UUID.randomUUID();
    }

    private boolean isRecorded(String eventId) {
        return jdbcClient.sql("SELECT count(*) FROM payment.webhook_events WHERE provider_event_id = :id")
                .param("id", "test-provider:" + eventId)
                .query(Long.class)
                .single() == 1L;
    }
}
