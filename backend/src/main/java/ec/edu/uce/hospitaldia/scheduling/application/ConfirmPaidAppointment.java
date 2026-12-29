package ec.edu.uce.hospitaldia.scheduling.application;

import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentConfirmed;
import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentStatus;
import java.time.Clock;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Confirms a PENDING appointment whose payment was verified (DP-236, BR-08, BR-19).
 *
 * <p>The Payment context calls both steps in its own transaction: it locks the appointment, closes the
 * payment and confirms. The row lock is taken first, as in {@link ExpireUnpaidHold} and
 * {@link CancelAppointment}, so only one of them changes a pending appointment.
 */
@Service
public class ConfirmPaidAppointment {

    /** Reason saved with the event of an appointment confirmed by its payment. */
    public static final String PAYMENT_SUCCEEDED = "PAYMENT_SUCCEEDED";

    private final AppointmentRepository appointments;
    private final AppointmentEvents events;
    private final Clock clock;

    public ConfirmPaidAppointment(AppointmentRepository appointments, AppointmentEvents events, Clock clock) {
        this.appointments = appointments;
        this.events = events;
        this.clock = clock;
    }

    /**
     * Locks the appointment until the transaction of the caller ends.
     *
     * @return true when it is PENDING, false when it is in another state or does not exist
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean lockPending(UUID appointmentId) {
        Objects.requireNonNull(appointmentId, "appointmentId must not be null");
        return appointments.lockForChange(appointmentId)
                .filter(appointment -> appointment.status() == AppointmentStatus.PENDING)
                .isPresent();
    }

    /**
     * Sets the appointment to CONFIRMED and stores the {@link AppointmentConfirmed} event.
     *
     * @throws IllegalStateException when the appointment is not PENDING, so the payment is rolled back
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void confirm(UUID appointmentId) {
        Objects.requireNonNull(appointmentId, "appointmentId must not be null");
        UUID patientId = appointments.markConfirmed(appointmentId)
                .orElseThrow(() -> new IllegalStateException("Appointment " + appointmentId + " is not PENDING"));
        events.record(new AppointmentConfirmed(appointmentId, patientId, PAYMENT_SUCCEEDED, clock.instant()));
    }
}
