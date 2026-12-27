package ec.edu.uce.hospitaldia.scheduling.application;

/** Thrown when the slot starts too soon or too late to be booked now (BR-05). */
public class SlotOutsideBookingWindowException extends RuntimeException {

    public SlotOutsideBookingWindowException() {
        super("The slot must start between 1 and 24 hours from now");
    }
}
