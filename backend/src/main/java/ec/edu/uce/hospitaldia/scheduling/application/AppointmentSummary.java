package ec.edu.uce.hospitaldia.scheduling.application;

import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentStatus;
import ec.edu.uce.hospitaldia.scheduling.domain.BillingMode;
import java.time.Instant;
import java.util.UUID;

/**
 * Read model of an appointment in the patient's history. It carries only Scheduling data;
 * professional and care unit names stay in Catalog.
 *
 * @param cancellationReason present only when the appointment was cancelled, for example
 *     PAYMENT_EXPIRED
 */
public record AppointmentSummary(
        UUID id,
        UUID professionalId,
        UUID careUnitId,
        Instant start,
        Instant end,
        AppointmentStatus status,
        BillingMode billingMode,
        String cancellationReason) {}