package ec.edu.uce.hospitaldia.scheduling.application;

/**
 * Thrown when the requested slot cannot be booked, or can no longer be booked because another active
 * appointment took it (BR-03). It is a conflict: the patient can choose another slot.
 */
public class SlotUnavailableException extends RuntimeException {

    public SlotUnavailableException(String message) {
        super(message);
    }

    public SlotUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
