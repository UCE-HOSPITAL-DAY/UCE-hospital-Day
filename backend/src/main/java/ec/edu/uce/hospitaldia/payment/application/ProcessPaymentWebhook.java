package ec.edu.uce.hospitaldia.payment.application;

import ec.edu.uce.hospitaldia.shared.webhook.WebhookEvent;
import org.springframework.stereotype.Service;

/**
 * Entry point for the verified events of the payment provider (DP-235). It is called once per event,
 * in the transaction that records it: if it fails, the event is not recorded and the provider sends
 * it again.
 *
 * <p>For now it only accepts the event. DP-236 confirms the payment and the appointment here.
 */
@Service
public class ProcessPaymentWebhook {

    public void process(WebhookEvent event) {
        // Nothing to do until DP-236.
    }
}
