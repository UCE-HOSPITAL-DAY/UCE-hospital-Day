package ec.edu.uce.hospitaldia.payment.application;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Public contract of the Payment context to hold a paid reservation until it is paid (DP-141).
 *
 * <p>It joins the transaction of the caller, so the reservation and its payment are saved together
 * or not at all.
 */
public interface PaidReservationHolds {

    /**
     * Opens a PENDING payment for the appointment.
     *
     * @param amountMinor non-negative amount in minor units (cents for USD), captured at booking
     * @param currency ISO 4217 currency code, for example {@code USD}
     * @param expiresAt time when the hold ends if the payment has not been verified
     */
    void open(UUID appointmentId, long amountMinor, String currency, Instant expiresAt);

    /**
     * Sets the PENDING payment of the appointment to EXPIRED, so it can no longer be paid. It does
     * nothing when there is no pending payment; it never refunds.
     */
    void expire(UUID appointmentId);

    /**
     * Returns the appointments whose payment is still PENDING and whose hold ended at or before
     * {@code now} (BR-19), oldest first and at most {@code limit}. It changes nothing.
     */
    List<UUID> appointmentsWithExpiredHold(Instant now, int limit);
}
