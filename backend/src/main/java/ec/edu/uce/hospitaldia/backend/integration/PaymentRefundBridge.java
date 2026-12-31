package ec.edu.uce.hospitaldia.backend.integration;

import ec.edu.uce.hospitaldia.payment.application.RefundablePayments;
import ec.edu.uce.hospitaldia.scheduling.application.PaymentRefundRequester;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Connects the hospital cancellation in Scheduling to the refunds in Payment (DP-356) without either
 * bounded context depending on the other. It runs in the cancellation transaction.
 */
@Component
class PaymentRefundBridge implements PaymentRefundRequester {

    private final RefundablePayments refundablePayments;

    PaymentRefundBridge(RefundablePayments refundablePayments) {
        this.refundablePayments = refundablePayments;
    }

    @Override
    public void requestRefund(UUID appointmentId) {
        refundablePayments.markRefundPending(appointmentId);
    }
}
