package ec.edu.uce.hospitaldia.scheduling.application;

import ec.edu.uce.hospitaldia.scheduling.domain.Appointment;
import ec.edu.uce.hospitaldia.scheduling.domain.AttendanceOutcome;
import ec.edu.uce.hospitaldia.scheduling.domain.TimeSlot;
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

    /**
     * Sets the appointment to the status of the attendance result. Both results are final, and neither
     * occupies the slot any more, because only PENDING and CONFIRMED appointments do.
     */
    void markAttendance(UUID appointmentId, AttendanceOutcome outcome);

    /**
     * Sets a PENDING appointment to CONFIRMED (DP-236).
     *
     * @return its patient, or empty when nothing changed because it does not exist or is not PENDING
     */
    Optional<UUID> markConfirmed(UUID appointmentId);

    /**
     * Moves a CONFIRMED appointment to a new slot in place (DP-157): the same row keeps its id, patient,
     * professional, care unit, status and billing mode, and its schedule revision goes up by one. Call
     * it inside the transaction that locked the appointment; if the transaction rolls back, the
     * original time and revision stay.
     *
     * @return the new schedule revision
     * @throws SlotUnavailableException when the professional or the patient already has an active
     *     appointment at the new time; the database rejects it, so the old slot is not released
     * @throws IllegalStateException when the appointment does not exist or is not CONFIRMED
     */
    long reschedule(UUID appointmentId, TimeSlot newSlot);
}
