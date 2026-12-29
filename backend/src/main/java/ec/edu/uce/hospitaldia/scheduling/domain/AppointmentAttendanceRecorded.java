package ec.edu.uce.hospitaldia.scheduling.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Domain event of an attendance result recorded by the assigned professional (BR-17). Audit and
 * Notifications consume it; it records who recorded which result and when.
 *
 * @param actorId user of the professional who recorded the result
 * @param outcome result recorded, the same status saved with the appointment
 * @param occurredAt time of the change, from the backend clock
 */
public record AppointmentAttendanceRecorded(
        UUID appointmentId, UUID actorId, AttendanceOutcome outcome, Instant occurredAt) {

    public AppointmentAttendanceRecorded {
        Objects.requireNonNull(appointmentId, "appointmentId");
        Objects.requireNonNull(actorId, "actorId");
        Objects.requireNonNull(outcome, "outcome");
        Objects.requireNonNull(occurredAt, "occurredAt");
    }
}
