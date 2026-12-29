package ec.edu.uce.hospitaldia.payment.application;

import ec.edu.uce.hospitaldia.payment.application.CheckoutGateway.GatewaySession;
import java.time.Clock;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Opens the checkout of a held appointment for its patient (DP-232).
 *
 * <p>The amount is always the one saved at booking, never the current tariff nor a value sent by the
 * client (BR-34). The hold decides until when the appointment can be paid (BR-19); the provider
 * session may outlive it, and a late payment is handled when its webhook arrives.
 *
 * <p>The provider is called outside a database transaction, so a slow answer does not hold a
 * connection. Only the session id is written afterwards, so a provider error leaves nothing saved.
 */
@Service
public class CreateCheckoutSession {

    private final PayableAppointmentQuery appointments;
    private final PendingPayments payments;
    private final CheckoutGateway gateway;
    private final Clock clock;

    public CreateCheckoutSession(
            PayableAppointmentQuery appointments, PendingPayments payments, CheckoutGateway gateway, Clock clock) {
        this.appointments = appointments;
        this.payments = payments;
        this.gateway = gateway;
        this.clock = clock;
    }

    /**
     * Creates the checkout, or returns the same one when it is requested again.
     *
     * @param patientSubject the {@code sub} claim of the validated access token
     * @throws ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException when the appointment does
     *     not exist or belongs to another patient
     * @throws CheckoutNotAllowedException when the appointment is not awaiting a payment
     * @throws PaymentHoldExpiredException when the hold has ended
     * @throws PaymentGatewayUnavailableException when the provider is not configured
     * @throws PaymentGatewayException when the provider fails
     */
    public CheckoutSession create(UUID appointmentId, String patientSubject) {
        Objects.requireNonNull(appointmentId, "appointmentId must not be null");
        Objects.requireNonNull(patientSubject, "patientSubject must not be null");
        if (!appointments.isAwaitingPayment(appointmentId, patientSubject)) {
            throw new CheckoutNotAllowedException();
        }
        PendingPayment payment =
                payments.findByAppointment(appointmentId).orElseThrow(CheckoutNotAllowedException::new);
        if (!clock.instant().isBefore(payment.holdExpiresAt())) {
            throw new PaymentHoldExpiredException();
        }

        GatewaySession session = gateway.openSession(payment);
        // The appointment may have been cancelled while the provider answered: its URL is not returned.
        if (!payments.saveCheckoutSession(payment.id(), session.id())) {
            throw new CheckoutNotAllowedException();
        }
        return new CheckoutSession(payment.id(), session.url(), payment.holdExpiresAt());
    }
}
