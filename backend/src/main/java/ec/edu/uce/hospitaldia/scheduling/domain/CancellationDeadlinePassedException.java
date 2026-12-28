package ec.edu.uce.hospitaldia.scheduling.domain;

/** Thrown when a patient tries to cancel less than 30 minutes before the start (BR-06). */
public class CancellationDeadlinePassedException extends RuntimeException {

    public CancellationDeadlinePassedException(String message) {
        super(message);
    }
}
