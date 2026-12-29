package ec.edu.uce.hospitaldia.payment.infrastructure;

import ec.edu.uce.hospitaldia.payment.application.PaidCheckout;
import ec.edu.uce.hospitaldia.payment.application.PaymentEventReader;
import ec.edu.uce.hospitaldia.shared.webhook.WebhookEvent;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Anti-corruption layer for the Stripe events (DP-236). It reads only the values needed to verify the
 * payment, never the personal data that Stripe adds. The metadata is the one that
 * {@link StripeCheckoutGateway} sent.
 */
@Component
class StripePaymentEventReader implements PaymentEventReader {

    private static final String CHECKOUT_COMPLETED = "checkout.session.completed";
    private static final String PAID = "paid";
    private static final JsonMapper JSON = JsonMapper.shared();

    @Override
    public Optional<PaidCheckout> paidCheckout(WebhookEvent event) {
        if (!CHECKOUT_COMPLETED.equals(event.type())) {
            return Optional.empty();
        }
        JsonNode session = JSON.readTree(event.rawBody()).path("data").path("object");
        if (!PAID.equals(text(session, "payment_status"))) {
            return Optional.empty();
        }
        JsonNode metadata = session.path("metadata");
        JsonNode amount = session.path("amount_total");
        return Optional.of(new PaidCheckout(
                text(session, "id"),
                uuid(metadata, "paymentId"),
                uuid(metadata, "appointmentId"),
                amount.isIntegralNumber() && amount.canConvertToLong() ? amount.longValue() : null,
                text(session, "currency")));
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.path(field);
        return value.isString() ? value.stringValue() : null;
    }

    private static UUID uuid(JsonNode node, String field) {
        String value = text(node, field);
        try {
            return value == null ? null : UUID.fromString(value);
        } catch (IllegalArgumentException notAnId) {
            return null;
        }
    }
}
