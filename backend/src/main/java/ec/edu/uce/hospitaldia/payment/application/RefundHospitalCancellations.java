package ec.edu.uce.hospitaldia.payment.application;

import org.springframework.stereotype.Service;

/**
 * Refunds in Stripe the payments of appointments cancelled by the hospital (DP-356). Each refund is
 * sent outside any database transaction, after the cancellation was committed; a failed refund stays
 * REFUND_PENDING and is tried again in the next run.
 */
@Service
public class RefundHospitalCancellations {

    private final RefundablePayments payments;
    private final RefundGateway gateway;

    public RefundHospitalCancellations(RefundablePayments payments, RefundGateway gateway) {
        this.payments = payments;
        this.gateway = gateway;
    }

    /** Sends the refund of up to {@code limit} waiting payments; the rest go in the next run. */
    public void refundPending(int limit) {
        for (RefundablePayment payment : payments.refundPending(limit)) {
            if (gateway.refund(payment)) {
                payments.markRefunded(payment.id());
            }
        }
    }
}
