package ec.edu.uce.hospitaldia.shared.error;

/**
 * Thrown by application services when a requested resource does not exist or is not visible to
 * the caller. The web layer turns it into a 404 response with the common {@code ApiError} body.
 * Plain Java, so domain and application code can use it without depending on Spring.
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
