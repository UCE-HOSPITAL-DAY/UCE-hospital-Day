package ec.edu.uce.hospitaldia.scheduling.domain;

/** Thrown when an administrative cancellation has no reason, or one that is too long (BR-06, DP-224). */
public class CancellationReasonRequiredException extends RuntimeException {

    public CancellationReasonRequiredException(String message) {
        super(message);
    }
}
