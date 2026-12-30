package ec.edu.uce.hospitaldia.scheduling.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Domain event of a successful cancellation (Confluence "Domain-Driven Design"). Audit and
 * Notifications consume it; it records who cancelled, why and when (BR-06).
 *
 * @param actorId user who cancelled the appointment
 * @param reason why it was cancelled, the same code saved with the appointment
 * @param note the administrator's own words for an administrative cancellation (DP-224); null otherwise
 * @param occurredAt time of the cancellation, from the backend clock
 */
public record AppointmentCancelled(UUID appointmentId, UUID actorId, String reason, String note, Instant occurredAt) {

    /** A cancellation without a note, such as one requested by the patient. */
    public AppointmentCancelled(UUID appointmentId, UUID actorId, String reason, Instant occurredAt) {
        this(appointmentId, actorId, reason, null, occurredAt);
    }

    public AppointmentCancelled {
        Objects.requireNonNull(appointmentId, "appointmentId");
        Objects.requireNonNull(actorId, "actorId");
        Objects.requireNonNull(reason, "reason");
        Objects.requireNonNull(occurredAt, "occurredAt");
    }
}
