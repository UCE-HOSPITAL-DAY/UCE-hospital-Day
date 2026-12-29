package ec.edu.uce.hospitaldia.payment.application;

/** Thrown when the payment provider fails. It carries no provider detail; the adapter logs it. */
public class PaymentGatewayException extends RuntimeException {

    public PaymentGatewayException() {
        super("The payment provider could not open the checkout, try again");
    }
}
