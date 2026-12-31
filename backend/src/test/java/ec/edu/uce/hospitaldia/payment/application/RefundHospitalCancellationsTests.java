package ec.edu.uce.hospitaldia.payment.application;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RefundHospitalCancellationsTests {

    private final RefundablePayments payments = mock(RefundablePayments.class);
    private final RefundGateway gateway = mock(RefundGateway.class);
    private final RefundHospitalCancellations refunds = new RefundHospitalCancellations(payments, gateway);

    private final RefundablePayment accepted = new RefundablePayment(UUID.randomUUID(), UUID.randomUUID(), "cs_1");
    private final RefundablePayment failed = new RefundablePayment(UUID.randomUUID(), UUID.randomUUID(), "cs_2");

    @Test
    void onlyARefundAcceptedByStripeIsMarkedRefunded() {
        when(payments.refundPending(10)).thenReturn(List.of(accepted, failed));
        when(gateway.refund(accepted)).thenReturn(true);
        when(gateway.refund(failed)).thenReturn(false);

        refunds.refundPending(10);

        verify(payments).markRefunded(accepted.id());
        // The failed one stays REFUND_PENDING and is tried again in the next run.
        verify(payments, never()).markRefunded(failed.id());
    }

    @Test
    void withNothingWaitingStripeIsNotCalled() {
        when(payments.refundPending(10)).thenReturn(List.of());

        refunds.refundPending(10);

        verify(gateway, never()).refund(any());
    }
}
