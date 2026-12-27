package ec.edu.uce.hospitaldia.scheduling.application;

import ec.edu.uce.hospitaldia.scheduling.domain.Appointment;
import ec.edu.uce.hospitaldia.scheduling.domain.BillingMode;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Saves a new appointment and, only when it must be paid, opens its payment hold (DP-141).
 *
 * <p>Both writes share one transaction: if the hold cannot be opened, the appointment is not saved
 * either. A {@link BillingMode#FREE_STUDENT} appointment never creates a payment. It does not check
 * availability or patient limits; the booking use case does (DP-142).
 */
@Service
public class BookingPersistence {

    private final AppointmentRepository appointments;
    private final PaymentHoldOpener paymentHolds;

    public BookingPersistence(AppointmentRepository appointments, PaymentHoldOpener paymentHolds) {
        this.appointments = appointments;
        this.paymentHolds = paymentHolds;
    }

    @Transactional
    public void save(Appointment appointment) {
        Objects.requireNonNull(appointment, "appointment must not be null");
        appointments.save(appointment);
        if (appointment.billingMode() == BillingMode.SANDBOX_PAYMENT_REQUIRED) {
            paymentHolds.open(
                    appointment.id(),
                    appointment.price().orElseThrow(),
                    appointment.holdExpiresAt().orElseThrow());
        }
    }
}
