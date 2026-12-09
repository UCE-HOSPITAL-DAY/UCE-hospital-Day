package ec.edu.uce.hospitaldia.shared.error;

/** Thrown when a requested resource does not exist. Answered with 404 by GlobalExceptionHandler. */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}