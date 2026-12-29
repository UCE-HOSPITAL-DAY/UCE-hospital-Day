package ec.edu.uce.hospitaldia.payment.application;

import ec.edu.uce.hospitaldia.shared.webhook.WebhookEvent;
import java.util.Optional;

/** Output port: translates the events of the payment provider. */
public interface PaymentEventReader {

    /** Returns the checkout that the event reports as paid, or empty for any other event. */
    Optional<PaidCheckout> paidCheckout(WebhookEvent event);
}
