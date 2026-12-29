package ec.edu.uce.hospitaldia.payment.application;

import java.time.Instant;
import java.util.UUID;

/**
 * Checkout ready to be paid by the patient.
 *
 * @param checkoutUrl payment page of the provider
 * @param holdExpiresAt end of the appointment hold; the page of the provider may stay open longer
 */
public record CheckoutSession(UUID paymentId, String checkoutUrl, Instant holdExpiresAt) {}
