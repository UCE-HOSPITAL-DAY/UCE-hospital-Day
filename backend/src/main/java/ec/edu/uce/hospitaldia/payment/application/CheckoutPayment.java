package ec.edu.uce.hospitaldia.payment.application;

import java.util.UUID;

/**
 * Payment to compare with the checkout that the provider reports as paid.
 *
 * @param checkoutSessionId session opened for the payment, or {@code null} when it has none
 * @param amountMinor amount captured at booking, in minor units (BR-34)
 * @param succeeded whether the payment was already verified
 */
public record CheckoutPayment(
        UUID appointmentId, String checkoutSessionId, long amountMinor, String currency, boolean succeeded) {

    /** Returns true when the session, the appointment and the price are those of this payment. */
    boolean matches(PaidCheckout checkout) {
        return appointmentId.equals(checkout.appointmentId())
                && checkoutSessionId != null
                && checkoutSessionId.equals(checkout.sessionId())
                && checkout.amountMinor() != null
                && amountMinor == checkout.amountMinor()
                && currency.equalsIgnoreCase(checkout.currency());
    }
}
