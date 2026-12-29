package ec.edu.uce.hospitaldia.payment.application;

/** Thrown when the hold of the appointment ended before the checkout was requested (BR-19). */
public class PaymentHoldExpiredException extends RuntimeException {

    public PaymentHoldExpiredException() {
        super("The time to pay for the appointment has ended");
    }
}
