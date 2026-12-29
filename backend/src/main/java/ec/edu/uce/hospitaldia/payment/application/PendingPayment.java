package ec.edu.uce.hospitaldia.payment.application;

import java.time.Instant;
import java.util.UUID;

/**
 * Unpaid payment of an appointment, with the price captured at booking (BR-34).
 *
 * @param amountMinor amount in minor units (cents for USD)
 * @param holdExpiresAt time when the hold ends and the appointment can no longer be paid (BR-19)
 */
public record PendingPayment(UUID id, UUID appointmentId, long amountMinor, String currency, Instant holdExpiresAt) {}
