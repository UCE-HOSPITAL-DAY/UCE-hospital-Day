package ec.edu.uce.hospitaldia.payment.application;

import java.util.UUID;

/** A payment waiting to be refunded, with the Stripe checkout that charged it. */
public record RefundablePayment(UUID id, UUID appointmentId, String checkoutSessionId) {}
