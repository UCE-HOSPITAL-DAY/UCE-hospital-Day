package ec.edu.uce.hospitaldia.scheduling.application;

import java.util.Optional;
import java.util.UUID;

/** Output port: the link between a professional and its Identity user, decided by the Catalog context. */
public interface ProfessionalUserQuery {

    /** Returns the user id of the professional, or empty when the professional does not exist. */
    Optional<UUID> userIdOf(UUID professionalId);

    /** Returns the professional linked to the user, or empty when the user is not a professional. */
    Optional<UUID> professionalIdOf(UUID userId);
}