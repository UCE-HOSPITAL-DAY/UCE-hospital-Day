package ec.edu.uce.hospitaldia.payment.infrastructure.web;

/** Thrown when a signed body is not a Stripe event. It carries no part of the body. */
class InvalidStripeEventException extends RuntimeException {

    InvalidStripeEventException() {
        super("The request body is not a valid Stripe event.");
    }
}
