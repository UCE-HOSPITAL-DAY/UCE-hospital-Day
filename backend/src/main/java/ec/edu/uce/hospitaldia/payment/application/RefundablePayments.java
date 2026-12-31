package ec.edu.uce.hospitaldia.payment.application;

import java.util.List;
import java.util.UUID;

/** Payments of appointments cancelled by the hospital (DP-356). */
public interface RefundablePayments {

    /**
     * Sets the SUCCEEDED payment of the appointment to REFUND_PENDING. It does nothing when there is no
     * succeeded payment.
     */
    void markRefundPending(UUID appointmentId);

    /** Returns the REFUND_PENDING payments, oldest first and at most {@code limit}. It changes nothing. */
    List<RefundablePayment> refundPending(int limit);

    /** Sets a REFUND_PENDING payment to REFUNDED. */
    void markRefunded(UUID paymentId);
}
