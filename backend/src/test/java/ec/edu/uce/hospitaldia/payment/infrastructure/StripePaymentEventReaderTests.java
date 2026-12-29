package ec.edu.uce.hospitaldia.payment.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import ec.edu.uce.hospitaldia.payment.application.PaidCheckout;
import ec.edu.uce.hospitaldia.shared.webhook.WebhookEvent;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class StripePaymentEventReaderTests {

    private static final String COMPLETED = "checkout.session.completed";
    private static final UUID PAYMENT = UUID.randomUUID();
    private static final UUID APPOINTMENT = UUID.randomUUID();

    private final StripePaymentEventReader reader = new StripePaymentEventReader();

    @Test
    void readsAPaidCheckout() {
        assertThat(read(COMPLETED, """
                {"id": "cs_test_1", "payment_status": "paid", "amount_total": 1500, "currency": "usd",
                 "metadata": {"paymentId": "%s", "appointmentId": "%s"}}
                """.formatted(PAYMENT, APPOINTMENT)))
                .contains(new PaidCheckout("cs_test_1", PAYMENT, APPOINTMENT, 1500L, "usd"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "{\"payment_status\": \"paid\"}",
        "{\"payment_status\": \"paid\", \"metadata\": null, \"amount_total\": null, \"currency\": null}",
        "{\"payment_status\": \"paid\", \"metadata\": {\"paymentId\": \"x\", \"appointmentId\": 1},"
                + " \"id\": 5, \"amount_total\": \"1500\", \"currency\": 840}",
        "{\"payment_status\": \"paid\", \"amount_total\": 15.5}"
    })
    void aMissingOrInvalidValueIsNull(String session) {
        assertThat(read(COMPLETED, session)).contains(new PaidCheckout(null, null, null, null, null));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"payment_status\": \"unpaid\"}", "{\"payment_status\": \"no_payment_required\"}",
        "{}", "null", "[]"})
    void aCheckoutThatIsNotPaidIsIgnored(String session) {
        assertThat(read(COMPLETED, session)).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"checkout.session.expired", "payment_intent.succeeded"})
    void otherEventsAreIgnored(String type) {
        assertThat(read(type, "{\"payment_status\": \"paid\"}")).isEmpty();
    }

    private Optional<PaidCheckout> read(String type, String session) {
        String body = "{\"id\": \"evt_1\", \"type\": \"" + type + "\", \"data\": {\"object\": " + session + "}}";
        return reader.paidCheckout(new WebhookEvent("evt_1", type, body.getBytes(StandardCharsets.UTF_8)));
    }
}
