package ec.edu.uce.hospitaldia.payment.application;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Output port: the payments verified by the provider events. */
public interface CheckoutPayments {

    /** Returns the payment in any status, or empty when it does not exist. */
    Optional<CheckoutPayment> find(UUID paymentId);

    /**
     * Sets the payment to SUCCEEDED only if it is PENDING and its hold ends after {@code now} (BR-19).
     *
     * @return false when nothing changed
     */
    boolean markSucceeded(UUID paymentId, Instant now);
}
