package ec.edu.uce.hospitaldia.catalog.application;

import java.util.UUID;

/** Thrown when the user is already linked to another professional, active or not. It is a conflict. */
public class ProfessionalUserTakenException extends RuntimeException {

    public ProfessionalUserTakenException(UUID userId, Throwable cause) {
        super("User " + userId + " is already linked to a professional", cause);
    }
}
