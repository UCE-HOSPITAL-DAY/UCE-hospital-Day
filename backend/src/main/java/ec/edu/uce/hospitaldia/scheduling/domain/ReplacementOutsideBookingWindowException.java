package ec.edu.uce.hospitaldia.scheduling.domain;

/** Thrown when the new start of a rescheduled appointment is not 1 to 24 hours ahead (BR-05). */
public class ReplacementOutsideBookingWindowException extends RuntimeException {

    public ReplacementOutsideBookingWindowException(String message) {
        super(message);
    }
}
