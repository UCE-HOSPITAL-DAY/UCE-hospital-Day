package ec.edu.uce.hospitaldia.scheduling.application;

import java.util.Optional;
import java.util.UUID;

/** Output port: the appointment history of one patient, active and past. */
public interface PersonalAppointmentsReader {

    /**
     * Returns one page of the patient's appointments in every status, the most recent first. Ties
     * on the start time are ordered by the appointment identifier, so pages never repeat a row.
     *
     * @param page zero-based page number
     */
    AppointmentHistoryPage historyOf(UUID patientId, int page, int size);
      /** Returns the appointment with its owner, or empty when it does not exist. */
    Optional<StoredAppointment> findById(UUID appointmentId);
}