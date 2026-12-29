package ec.edu.uce.hospitaldia.payment.infrastructure.web;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import ec.edu.uce.hospitaldia.shared.webhook.WebhookEventRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** DP-235: without a signing secret the application starts and the webhook asks Stripe to retry. */
@SpringBootTest(classes = BackendApplication.class, properties = "stripe.webhook-secret=")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class StripeWebhookWithoutSecretTests {

    private static final String PATH = "/api/v1/webhooks/stripe";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private WebhookEventRegistry eventRegistry;

    @Test
    void answers503AndRecordsNothing() throws Exception {
        mockMvc.perform(post(PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Stripe-Signature", "t=1,v1=00")
                        .content("{\"id\": \"evt_1\", \"type\": \"checkout.session.completed\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("PAYMENT_GATEWAY_UNAVAILABLE"))
                .andExpect(jsonPath("$.path").value(PATH));

        verifyNoInteractions(eventRegistry);
    }
}
