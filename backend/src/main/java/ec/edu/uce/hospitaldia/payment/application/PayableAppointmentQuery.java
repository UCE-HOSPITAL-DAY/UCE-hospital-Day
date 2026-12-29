package ec.edu.uce.hospitaldia.payment.application;

import java.util.UUID;

/** Output port: whether an appointment can be paid, owned by the Scheduling context. */
public interface PayableAppointmentQuery {

    /**
     * Returns true when the appointment is PENDING and requires a payment.
     *
     * @param patientSubject the {@code sub} claim of the validated access token
     * @throws ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException when the appointment does
     *     not exist or belongs to another patient
     */
    boolean isAwaitingPayment(UUID appointmentId, String patientSubject);
}
