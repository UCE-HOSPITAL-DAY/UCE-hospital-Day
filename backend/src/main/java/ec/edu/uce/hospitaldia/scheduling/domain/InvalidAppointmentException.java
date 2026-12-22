package ec.edu.uce.hospitaldia.scheduling.domain;

/** Thrown when an appointment would be created with missing data or an invalid initial state. */
public class InvalidAppointmentException extends IllegalArgumentException {

    public InvalidAppointmentException(String message) {
        super(message);
    }
}
