package ec.edu.uce.hospitaldia.payment.application;

/** Output port: the external provider that hosts the payment page. */
public interface CheckoutGateway {

    /**
     * Opens the checkout session of a payment for its exact amount. Repeating the call for the same
     * payment returns the same session, so it never charges twice.
     *
     * @throws PaymentGatewayUnavailableException when the provider is not configured
     * @throws PaymentGatewayException when the provider rejects the request or does not answer
     */
    GatewaySession openSession(PendingPayment payment);

    /**
     * Session created by the provider.
     *
     * @param url page where the patient pays
     */
    record GatewaySession(String id, String url) {}
}
