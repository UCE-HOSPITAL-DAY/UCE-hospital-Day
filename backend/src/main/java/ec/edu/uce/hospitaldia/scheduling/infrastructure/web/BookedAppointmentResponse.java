package ec.edu.uce.hospitaldia.scheduling.infrastructure.web;

import com.fasterxml.jackson.annotation.JsonInclude;
import ec.edu.uce.hospitaldia.scheduling.domain.Appointment;
import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentStatus;
import ec.edu.uce.hospitaldia.scheduling.domain.BillingMode;
import ec.edu.uce.hospitaldia.scheduling.domain.PriceSnapshot;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

/**
 * Result of a booking. The amount, the currency and the hold are present only when the appointment
 * must be paid; they are always calculated by the server.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record BookedAppointmentResponse(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID appointmentId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AppointmentStatus status,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) BillingMode billingMode,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID professionalId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID careUnitId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant start,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant end,
        @Schema(description = "Amount to pay in minor units (cents for USD); only when payment is required")
                Long amountMinor,
        @Schema(description = "ISO 4217 currency code; only when payment is required") String currency,
        @Schema(description = "Time when the unpaid slot is released; only when payment is required")
                Instant holdExpiresAt) {

    static BookedAppointmentResponse of(Appointment appointment) {
        return new BookedAppointmentResponse(
                appointment.id(),
                appointment.status(),
                appointment.billingMode(),
                appointment.professionalId(),
                appointment.careUnitId(),
                appointment.timeSlot().start(),
                appointment.timeSlot().end(),
                appointment.price().map(PriceSnapshot::amountMinor).orElse(null),
                appointment.price().map(PriceSnapshot::currency).orElse(null),
                appointment.holdExpiresAt().orElse(null));
    }
}
