package ec.edu.uce.hospitaldia.scheduling.domain;

/** Thrown when a patient tries to reschedule less than 30 minutes before the original start. */
public class RescheduleDeadlinePassedException extends RuntimeException {

    public RescheduleDeadlinePassedException(String message) {
        super(message);
    }
}
