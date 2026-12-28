package ec.edu.uce.hospitaldia.payment.application;

import java.time.Instant;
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
}
