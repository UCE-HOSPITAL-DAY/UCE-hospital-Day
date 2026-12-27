package ec.edu.uce.hospitaldia.scheduling.application;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Request to book one appointment slot (DP-142). It has no price, currency, exemption or status: the
 * backend decides them.
 *
 * @param patientId the authenticated patient, taken from the validated access token
 * @param patientEmail the email claims of the same token
 * @param professionalId the professional who attends the appointment
 * @param careUnitId the care unit that provides the service
 * @param slotStart start time of the requested slot
 */
public record BookAppointmentCommand(
        UUID patientId, PatientEmail patientEmail, UUID professionalId, UUID careUnitId, Instant slotStart) {

    public BookAppointmentCommand {
        Objects.requireNonNull(patientId, "patientId must not be null");
        Objects.requireNonNull(patientEmail, "patientEmail must not be null");
        Objects.requireNonNull(professionalId, "professionalId must not be null");
        Objects.requireNonNull(careUnitId, "careUnitId must not be null");
        Objects.requireNonNull(slotStart, "slotStart must not be null");
    }
}
