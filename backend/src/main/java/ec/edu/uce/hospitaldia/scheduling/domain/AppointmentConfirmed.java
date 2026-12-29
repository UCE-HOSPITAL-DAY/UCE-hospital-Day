package ec.edu.uce.hospitaldia.scheduling.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Domain event of an appointment confirmed after its booking (Confluence "Domain-Driven Design").
 * Audit and Notifications consume it.
 *
 * @param actorId patient whose payment confirmed the appointment
 * @param reason why it was confirmed
 * @param occurredAt time of the confirmation, from the backend clock
 */
public record AppointmentConfirmed(UUID appointmentId, UUID actorId, String reason, Instant occurredAt) {

    public AppointmentConfirmed {
        Objects.requireNonNull(appointmentId, "appointmentId");
        Objects.requireNonNull(actorId, "actorId");
        Objects.requireNonNull(reason, "reason");
        Objects.requireNonNull(occurredAt, "occurredAt");
    }
}
