package ec.edu.uce.hospitaldia.scheduling.infrastructure.web;

import com.fasterxml.jackson.annotation.JsonInclude;
import ec.edu.uce.hospitaldia.scheduling.application.AppointmentSummary;
import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentStatus;
import ec.edu.uce.hospitaldia.scheduling.domain.BillingMode;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

/** One appointment as the API returns it. The times are ISO-8601 instants in UTC. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record AppointmentResponse(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID appointmentId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID professionalId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID careUnitId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant start,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant end,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AppointmentStatus status,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) BillingMode billingMode,
        @Schema(description = "Why the appointment was cancelled, for example PAYMENT_EXPIRED; only when cancelled")
                String cancellationReason) {

    static AppointmentResponse of(AppointmentSummary appointment) {
        return new AppointmentResponse(
                appointment.id(),
                appointment.professionalId(),
                appointment.careUnitId(),
                appointment.start(),
                appointment.end(),
                appointment.status(),
                appointment.billingMode(),
                appointment.cancellationReason());
    }
}