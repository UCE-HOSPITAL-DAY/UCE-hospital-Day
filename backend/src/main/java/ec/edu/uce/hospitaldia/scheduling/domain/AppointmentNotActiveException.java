package ec.edu.uce.hospitaldia.scheduling.domain;

/** Thrown when an appointment that is no longer PENDING or CONFIRMED would be changed. */
public class AppointmentNotActiveException extends RuntimeException {

    public AppointmentNotActiveException(String message) {
        super(message);
    }
}
