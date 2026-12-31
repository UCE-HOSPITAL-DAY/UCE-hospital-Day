package ec.edu.uce.hospitaldia.scheduling.application;

import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentCancelled;
import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentStatus;
import ec.edu.uce.hospitaldia.scheduling.domain.ModificationPolicy;
import ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cancels any active appointment on behalf of the hospital, with a mandatory reason (DP-224, N18).
 *
 * <p>Same transaction as the patient cancellation (DP-152): lock the appointment row, check the
 * administrative rule of {@link ModificationPolicy} on the locked state, set CANCELLED with reason
 * {@link #ADMIN_CANCELLED}, close an unpaid payment hold and store the {@link AppointmentCancelled}
 * event with the administrator and the note as the audit record. If any step fails, nothing is saved.
 * A payment that already succeeded is refunded by DP-356, which reads this event; nothing is refunded
 * here.
 */
@Service
public class CancelAppointmentAsAdmin {

    /** Reason saved with an appointment that the hospital cancelled. */
    public static final String ADMIN_CANCELLED = "ADMIN_CANCELLED";

    private final AppointmentRepository appointments;
    private final PaymentHoldCloser paymentHolds;
    private final PaymentRefundRequester paymentRefunds;
    private final AppointmentEvents events;
    private final Clock clock;

    public CancelAppointmentAsAdmin(
            AppointmentRepository appointments,
            PaymentHoldCloser paymentHolds,
            PaymentRefundRequester paymentRefunds,
            AppointmentEvents events,
            Clock clock) {
        this.appointments = appointments;
        this.paymentHolds = paymentHolds;
        this.paymentRefunds = paymentRefunds;
        this.events = events;
        this.clock = clock;
    }

    /**
     * Cancels the appointment for the hospital.
     *
     * @param adminId administrator who cancels, resolved from the authenticated user
     * @param note why the hospital cancels it; required
     * @throws ResourceNotFoundException when the appointment does not exist
     * @throws ec.edu.uce.hospitaldia.scheduling.domain.AppointmentNotActiveException when it is no longer
     *     PENDING or CONFIRMED
     * @throws ec.edu.uce.hospitaldia.scheduling.domain.CancellationReasonRequiredException when the note is
     *     missing, blank or too long
     */
    @Transactional
    public void cancel(UUID appointmentId, UUID adminId, String note) {
        Objects.requireNonNull(appointmentId, "appointmentId must not be null");
        Objects.requireNonNull(adminId, "adminId must not be null");

        LockedAppointment appointment = appointments.lockForChange(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment " + appointmentId + " not found"));
        String savedNote = ModificationPolicy.requireAdminCanCancel(appointment.status(), note);
        Instant now = clock.instant();

        appointments.markCancelled(appointmentId, ADMIN_CANCELLED);
        if (appointment.status() == AppointmentStatus.PENDING) {
            // A pending appointment is still waiting for its payment.
            paymentHolds.close(appointmentId);
        } else {
            // A confirmed appointment that was paid is refunded after the commit (DP-356).
            paymentRefunds.requestRefund(appointmentId);
        }
        events.record(new AppointmentCancelled(appointmentId, adminId, ADMIN_CANCELLED, savedNote, now));
    }
}
