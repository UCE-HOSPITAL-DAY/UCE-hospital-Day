package ec.edu.uce.hospitaldia.scheduling.application;

import ec.edu.uce.hospitaldia.scheduling.domain.PatientQuota;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Output port that serializes the quota check of one patient (DP-135, BR-04).
 *
 * <p>It must be called inside the transaction that will insert or move the appointment. It takes a
 * per-patient lock and then reads the patient's active appointments. A second booking of the same
 * patient waits for the first one and sees its result, so two simultaneous bookings cannot both pass
 * a quota that admits only one.
  
 * <p>Lock order: booking takes this patient lock, then the day lock, then inserts the appointment row
 * (the unique indexes of DP-134 protect the slot). Rescheduling (DP-158) first locks the existing
 * appointment row, then this patient lock and the day lock, and then updates that same row. A
 * cancellation locks only the row and booking never locks an existing row, so there is no wait cycle.
 * A transaction locks one patient.
 * The lock is released when the transaction commits or rolls back. Any lock added later must keep
 * one global order and be documented here, so concurrent transactions never wait for each other in
 * a cycle.
 */
public interface PatientQuotaLock {

    /**
     * Locks the patient until the current transaction ends and returns their active appointments.
     *
     * @param localDay day of the new start time in America/Guayaquil
     * @param excludedAppointmentId appointment being rescheduled, which is not counted; {@code null}
     *     when booking a new appointment
     */
    PatientQuota lockAndRead(UUID patientId, UUID careUnitId, LocalDate localDay, UUID excludedAppointmentId);
}