package ec.edu.uce.hospitaldia.payment.application;

import java.util.Optional;
import java.util.UUID;

/** Output port: the PENDING payments and their checkout session. */
public interface PendingPayments {

    /** Returns the PENDING payment of the appointment, or empty when it has none. */
    Optional<PendingPayment> findByAppointment(UUID appointmentId);

    /**
     * Saves the checkout session of the payment. Saving the same session again changes nothing.
     *
     * @return false when nothing was saved, because the payment is no longer PENDING or already has a
     *     different session
     */
    boolean saveCheckoutSession(UUID paymentId, String checkoutSessionId);
}
