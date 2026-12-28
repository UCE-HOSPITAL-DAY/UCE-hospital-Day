package ec.edu.uce.hospitaldia.scheduling.application;

import java.util.UUID;

/** Output port: closes the unpaid payment hold of an appointment, owned by the Payment context. */
public interface PaymentHoldCloser {

    /**
     * Ends the pending payment of the appointment in the current transaction. It does nothing when the
     * payment is no longer pending; it never refunds.
     */
    void close(UUID appointmentId);
}
