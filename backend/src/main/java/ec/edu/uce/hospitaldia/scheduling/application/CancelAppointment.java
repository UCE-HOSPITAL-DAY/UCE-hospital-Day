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
 * Cancels an appointment of the authenticated patient (DP-152, BR-06, BR-16).
 *
 * <p>One transaction locks the appointment row, checks the patient rule of {@link ModificationPolicy}
 * on the locked state with the backend clock, sets the appointment to CANCELLED, closes its unpaid
 * payment hold and stores the {@link AppointmentCancelled} event. If any step fails, nothing is
 * saved: the appointment keeps its slot and no event is left behind.
 */
@Service
public class CancelAppointment {

    /** Reason saved with an appointment that its patient cancelled. */
    public static final String PATIENT_REQUEST = "PATIENT_REQUEST";

    private final AppointmentRepository appointments;
    private final PaymentHoldCloser paymentHolds;
    private final AppointmentEvents events;
    private final Clock clock;

    public CancelAppointment(
            AppointmentRepository appointments, PaymentHoldCloser paymentHolds, AppointmentEvents events, Clock clock) {
        this.appointments = appointments;
        this.paymentHolds = paymentHolds;
        this.events = events;
        this.clock = clock;
    }

    /**
     * Cancels the appointment for its patient.
     *
     * @param patientId patient who asks to cancel, resolved from the authenticated user
     * @throws ResourceNotFoundException when the appointment does not exist
     * @throws ec.edu.uce.hospitaldia.scheduling.domain.AppointmentNotOwnedException when it belongs to
     *     another patient
     * @throws ec.edu.uce.hospitaldia.scheduling.domain.AppointmentNotActiveException when it is no longer
     *     PENDING or CONFIRMED
     * @throws ec.edu.uce.hospitaldia.scheduling.domain.CancellationDeadlinePassedException when less than
     *     30 minutes remain before the start
     */
    @Transactional
    public void cancel(UUID appointmentId, UUID patientId) {
        Objects.requireNonNull(appointmentId, "appointmentId must not be null");
        Objects.requireNonNull(patientId, "patientId must not be null");

        LockedAppointment appointment = appointments.lockForChange(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment " + appointmentId + " not found"));
        Instant now = clock.instant();
        ModificationPolicy.requirePatientCanCancel(
                patientId, appointment.patientId(), appointment.status(), appointment.start(), now);

        appointments.markCancelled(appointmentId, PATIENT_REQUEST);
        if (appointment.status() == AppointmentStatus.PENDING) {
            // A pending appointment is still waiting for its payment.
            paymentHolds.close(appointmentId);
        }
        events.record(new AppointmentCancelled(appointmentId, patientId, PATIENT_REQUEST, now));
    }
}
