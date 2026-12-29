package ec.edu.uce.hospitaldia.scheduling.application;

import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentStatus;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Expires one unpaid paid booking whose hold has ended (DP-237, BR-19). In one transaction it locks the
 * appointment row and, only if it is still PENDING, sets it to CANCELLED with reason PAYMENT_EXPIRED
 * and its payment to EXPIRED. The slot and the patient quota are released by that status change.
 *
 * <p>The row lock is taken first, as in a patient cancellation, so a cancellation, a payment
 * confirmation or a second backend replica running the same job wait and then see the new state; an
 * appointment that is no longer PENDING is left as it is.
 */
@Service
public class ExpireUnpaidHold {

    /** Reason saved with an appointment whose payment did not arrive in time. */
    public static final String PAYMENT_EXPIRED = "PAYMENT_EXPIRED";

    private final AppointmentRepository appointments;
    private final PaymentHoldCloser paymentHolds;

    public ExpireUnpaidHold(AppointmentRepository appointments, PaymentHoldCloser paymentHolds) {
        this.appointments = appointments;
        this.paymentHolds = paymentHolds;
    }

    /** Returns true when the appointment was expired, false when it was already in another state. */
    @Transactional
    public boolean expire(UUID appointmentId) {
        Objects.requireNonNull(appointmentId, "appointmentId must not be null");
        boolean pending = appointments.lockForChange(appointmentId)
                .filter(appointment -> appointment.status() == AppointmentStatus.PENDING)
                .isPresent();
        if (!pending) {
            return false;
        }
        appointments.markCancelled(appointmentId, PAYMENT_EXPIRED);
        paymentHolds.close(appointmentId);
        return true;
    }
}
