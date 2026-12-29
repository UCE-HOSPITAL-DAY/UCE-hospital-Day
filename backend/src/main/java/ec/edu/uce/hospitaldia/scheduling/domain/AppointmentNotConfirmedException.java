package ec.edu.uce.hospitaldia.scheduling.domain;

/** Thrown when an appointment that is not CONFIRMED would be rescheduled or get its attendance recorded (BR-17). */
public class AppointmentNotConfirmedException extends RuntimeException {

    public AppointmentNotConfirmedException(String message) {
        super(message);
    }
}
