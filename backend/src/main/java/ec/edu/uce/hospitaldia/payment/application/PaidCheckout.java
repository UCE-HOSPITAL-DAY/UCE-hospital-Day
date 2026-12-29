package ec.edu.uce.hospitaldia.payment.application;

import java.util.UUID;

/**
 * Checkout that the provider reports as paid. Any value is {@code null} when the event does not carry
 * it or it is not valid.
 *
 * @param amountMinor amount paid in minor units (cents for USD)
 * @param currency ISO 4217 currency code, in the letter case of the provider
 */
public record PaidCheckout(
        String sessionId, UUID paymentId, UUID appointmentId, Long amountMinor, String currency) {}
