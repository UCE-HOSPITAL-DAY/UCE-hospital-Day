package ec.edu.uce.hospitaldia.scheduling.infrastructure.web;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Body of a booking request. Any other field, such as a price, a status or an exemption, is ignored.
 * A missing field makes the body unreadable, which is answered with 400.
 */
public record BookAppointmentRequest(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID professionalId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID careUnitId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "2027-03-01T14:00:00Z",
                description = "Start of the slot (ISO 8601), on the 15-minute grid") Instant slotStart) {

    public BookAppointmentRequest {
        Objects.requireNonNull(professionalId, "professionalId is required");
        Objects.requireNonNull(careUnitId, "careUnitId is required");
        Objects.requireNonNull(slotStart, "slotStart is required");
    }
}
