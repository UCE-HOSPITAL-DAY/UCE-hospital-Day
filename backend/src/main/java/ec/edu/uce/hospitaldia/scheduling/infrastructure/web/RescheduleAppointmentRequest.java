package ec.edu.uce.hospitaldia.scheduling.infrastructure.web;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.Objects;

/**
 * Body of a reschedule request. The appointment comes from the path and the patient from the access
 * token, so the only thing the client chooses is the new start. A missing field makes the body
 * unreadable, which is answered with 400.
 */
public record RescheduleAppointmentRequest(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "2027-03-01T15:00:00Z",
                description = "New start of the appointment (ISO 8601), on the 15-minute grid") Instant slotStart) {

    public RescheduleAppointmentRequest {
        Objects.requireNonNull(slotStart, "slotStart is required");
    }
}
