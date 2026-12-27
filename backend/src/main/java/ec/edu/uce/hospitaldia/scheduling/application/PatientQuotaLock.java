package ec.edu.uce.hospitaldia.scheduling.application;

import ec.edu.uce.hospitaldia.scheduling.domain.PatientQuota;
import java.time.LocalDate;
import java.util.UUID;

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
