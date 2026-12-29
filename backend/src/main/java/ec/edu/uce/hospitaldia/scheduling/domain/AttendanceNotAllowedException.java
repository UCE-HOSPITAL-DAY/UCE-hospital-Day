package ec.edu.uce.hospitaldia.scheduling.domain;

/** Thrown when someone other than the assigned professional tries to record attendance (BR-17). */
public class AttendanceNotAllowedException extends RuntimeException {

    public AttendanceNotAllowedException(String message) {
        super(message);
    }
}
