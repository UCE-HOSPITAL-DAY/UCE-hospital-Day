package ec.edu.uce.hospitaldia.scheduling.application;

import java.util.UUID;

/** Port to the Payment context to refund an appointment that the hospital cancels (DP-356). */
public interface PaymentRefundRequester {

    /**
     * Marks the succeeded payment of the appointment to be refunded, in the current transaction. The
     * refund itself is sent to Stripe after the commit. It does nothing when the appointment has no
     * succeeded payment, for example a free student appointment.
     */
    void requestRefund(UUID appointmentId);
}
