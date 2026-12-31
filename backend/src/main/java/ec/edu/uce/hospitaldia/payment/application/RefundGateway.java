package ec.edu.uce.hospitaldia.payment.application;

/** Sends refunds to the payment provider (DP-356). */
public interface RefundGateway {

    /**
     * Refunds the whole amount of the payment. Repeating it for the same payment never refunds twice.
     *
     * @return true when the provider accepted the refund; false when it failed or is not configured, so the
     *     payment stays waiting for the next run
     */
    boolean refund(RefundablePayment payment);
}
