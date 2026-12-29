package ec.edu.uce.hospitaldia.scheduling.infrastructure.web;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.Objects;
public record RescheduleAppointmentRequest(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "2027-03-01T15:00:00Z",
                description = "New start of the appointment (ISO 8601), on the 15-minute grid") Instant slotStart) {

    public RescheduleAppointmentRequest {
        Objects.requireNonNull(slotStart, "slotStart is required");
    }
}