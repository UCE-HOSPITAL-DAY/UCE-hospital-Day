package ec.edu.uce.hospitaldia.payment.application;

import ec.edu.uce.hospitaldia.shared.webhook.WebhookEvent;
import java.time.Clock;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Processes the verified events of the payment provider (DP-235, DP-236). It is called once per event,
 * in the transaction that records it: if it fails, the event is not recorded and the provider sends
 * it again.
 *
 * <p>A paid checkout sets the payment to SUCCEEDED and the appointment to CONFIRMED together, only
 * while the hold is active (BR-19). A late payment, or one that does not match the booking, changes
 * nothing: the event stays recorded and a warning with its ids is left for review. It does not fail,
 * because sending the event again would give the same result. Every other event is ignored.
 */
@Service
public class ProcessPaymentWebhook {

    private static final Logger LOGGER = LoggerFactory.getLogger(ProcessPaymentWebhook.class);

    private final PaymentEventReader eventReader;
    private final CheckoutPayments payments;
    private final PaidAppointments appointments;
    private final Clock clock;

    public ProcessPaymentWebhook(
            PaymentEventReader eventReader, CheckoutPayments payments, PaidAppointments appointments, Clock clock) {
        this.eventReader = eventReader;
        this.payments = payments;
        this.appointments = appointments;
        this.clock = clock;
    }

    @Transactional
    public void process(WebhookEvent event) {
        eventReader.paidCheckout(event).ifPresent(this::confirm);
    }

    private void confirm(PaidCheckout checkout) {
        if (checkout.paymentId() == null || checkout.appointmentId() == null) {
            warn("it has no valid payment and appointment ids", checkout);
            return;
        }
        // The appointment is locked before the payment is read, as in the expiration and the
        // cancellation, so the values and the time checked below are still true when they are saved.
        boolean pending = appointments.lockPending(checkout.appointmentId());
        Optional<CheckoutPayment> payment = payments.find(checkout.paymentId());
        if (payment.filter(found -> found.matches(checkout)).isEmpty()) {
            warn("it does not match the session or the price of the booking", checkout);
            return;
        }
        if (payment.get().succeeded()) {
            return; // already confirmed by another event
        }
        if (!pending || !payments.markSucceeded(checkout.paymentId(), clock.instant())) {
            warn("it arrived after the hold ended or the appointment was closed", checkout);
            return;
        }
        appointments.confirm(checkout.appointmentId());
    }

    /** Logs ids only, no personal data. */
    private static void warn(String reason, PaidCheckout checkout) {
        LOGGER.warn("Paid checkout not applied, review it: {}. paymentId={} appointmentId={} sessionId={}",
                reason, checkout.paymentId(), checkout.appointmentId(), checkout.sessionId());
    }
}
