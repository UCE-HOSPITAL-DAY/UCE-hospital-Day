package ec.edu.uce.hospitaldia.scheduling.domain;

/** Thrown when a patient tries to change an appointment that another patient booked (BR-16). */
public class AppointmentNotOwnedException extends RuntimeException {

    public AppointmentNotOwnedException(String message) {
        super(message);
    }
}
