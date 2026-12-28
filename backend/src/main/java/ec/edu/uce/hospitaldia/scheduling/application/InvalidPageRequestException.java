package ec.edu.uce.hospitaldia.scheduling.application;

/** Thrown when a requested page number or page size is outside the allowed range. */
public class InvalidPageRequestException extends RuntimeException {

    public InvalidPageRequestException(String message) {
        super(message);
    }
}