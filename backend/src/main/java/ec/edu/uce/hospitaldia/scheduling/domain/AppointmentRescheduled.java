package ec.edu.uce.hospitaldia.scheduling.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Domain event of a successful rescheduling (Confluence "Domain-Driven Design"). Audit and
 * Notifications consume it; reminders of an older schedule revision are no longer valid.
 *
 * @param actorId patient who moved the appointment
 * @param scheduleRevision revision of the new schedule; the previous one is this value minus one
 * @param occurredAt time of the change, from the backend clock
 */
public record AppointmentRescheduled(UUID appointmentId, UUID actorId, long scheduleRevision, Instant occurredAt) {

    public AppointmentRescheduled {
        Objects.requireNonNull(appointmentId, "appointmentId");
        Objects.requireNonNull(actorId, "actorId");
        Objects.requireNonNull(occurredAt, "occurredAt");
    }
}
