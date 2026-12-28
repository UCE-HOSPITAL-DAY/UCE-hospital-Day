package ec.edu.uce.hospitaldia.scheduling.application;

import ec.edu.uce.hospitaldia.scheduling.domain.Appointment;
import java.util.Optional;
import java.util.UUID;

/** Output port: persistence of appointments. */
public interface AppointmentRepository {

    /**
     * Inserts a new appointment.
     *
     * @throws SlotUnavailableException when the professional or the patient already has an active
     *     appointment at that time
     */
    void save(Appointment appointment);

    /**
     * Locks the appointment row until the current transaction ends and returns its current state. Any
     * other change of the same appointment (payment, expiration, another cancellation) waits and then
     * sees this result. Empty when the appointment does not exist.
     */
    Optional<LockedAppointment> lockForChange(UUID appointmentId);

    /**
     * Sets the appointment to CANCELLED with its reason. The slot and the patient quota are released by
     * this change alone, because both only count PENDING and CONFIRMED appointments.
     */
    void markCancelled(UUID appointmentId, String reason);
}
