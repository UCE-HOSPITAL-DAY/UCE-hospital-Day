package ec.edu.uce.hospitaldia.scheduling.domain;

/** Thrown when an appointment that is not CONFIRMED would be rescheduled. */
public class AppointmentNotConfirmedException extends RuntimeException {

    public AppointmentNotConfirmedException(String message) {
        super(message);
    }
}
