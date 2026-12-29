package ec.edu.uce.hospitaldia.payment.application;

/** Thrown when the payment provider is not configured in this environment. */
public class PaymentGatewayUnavailableException extends RuntimeException {

    public PaymentGatewayUnavailableException() {
        super("Online payment is not available");
    }
}
