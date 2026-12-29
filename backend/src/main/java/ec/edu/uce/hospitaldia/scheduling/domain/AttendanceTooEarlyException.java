package ec.edu.uce.hospitaldia.scheduling.domain;

/**
 * Thrown when attendance is recorded too early: ATTENDED before the start or NO_SHOW before the end
 * of the appointment (BR-17).
 */
public class AttendanceTooEarlyException extends RuntimeException {

    public AttendanceTooEarlyException(String message) {
        super(message);
    }
}
