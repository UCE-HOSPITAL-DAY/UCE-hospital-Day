package ec.edu.uce.hospitaldia.payment.application;

/** Thrown when the appointment is not awaiting a payment: it is free, confirmed or cancelled. */
public class CheckoutNotAllowedException extends RuntimeException {

    public CheckoutNotAllowedException() {
        super("The appointment is not awaiting a payment");
    }
}
