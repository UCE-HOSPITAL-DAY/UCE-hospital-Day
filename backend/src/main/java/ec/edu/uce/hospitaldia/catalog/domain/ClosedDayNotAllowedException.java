package ec.edu.uce.hospitaldia.catalog.domain;

/** Thrown when a closed day breaks a rule of {@link ClosedDay}: weekend, too close, too far or already started. */
public class ClosedDayNotAllowedException extends RuntimeException {

    public ClosedDayNotAllowedException(String message) {
        super(message);
    }
}
