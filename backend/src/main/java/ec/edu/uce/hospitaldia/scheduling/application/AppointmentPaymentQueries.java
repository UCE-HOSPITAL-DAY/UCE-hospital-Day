package ec.edu.uce.hospitaldia.scheduling.application;

import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentStatus;
import ec.edu.uce.hospitaldia.scheduling.domain.BillingMode;
import ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Public contract of the Scheduling context for the payment of an appointment (DP-232). Only the
 * patient who owns the appointment gets an answer; for anyone else it does not exist.
 */
@Service
public class AppointmentPaymentQueries {

    private final PersonalAppointmentsReader appointments;
    private final PatientIdentityQuery identities;

    public AppointmentPaymentQueries(PersonalAppointmentsReader appointments, PatientIdentityQuery identities) {
        this.appointments = appointments;
        this.identities = identities;
    }

    /**
     * Tells whether the appointment is PENDING and requires a payment. A free, confirmed or cancelled
     * appointment is not awaiting one. The end of the hold belongs to the Payment context.
     *
     * @param patientSubject the {@code sub} claim of the validated access token
     * @throws ResourceNotFoundException when the appointment does not exist or is not the patient's
     */
    public boolean isAwaitingPayment(UUID appointmentId, String patientSubject) {
        Objects.requireNonNull(appointmentId, "appointmentId must not be null");
        Objects.requireNonNull(patientSubject, "patientSubject must not be null");
        AppointmentSummary appointment = identities.patientIdOf(patientSubject)
                .flatMap(patientId -> appointments.findById(appointmentId)
                        .filter(stored -> stored.patientId().equals(patientId)))
                .map(StoredAppointment::summary)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment " + appointmentId + " not found"));
        return appointment.status() == AppointmentStatus.PENDING
                && appointment.billingMode() == BillingMode.SANDBOX_PAYMENT_REQUIRED;
    }
}
