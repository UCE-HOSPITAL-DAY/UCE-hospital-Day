package ec.edu.uce.hospitaldia.scheduling.application;

import java.util.Optional;
import java.util.UUID;

/** Output port: the Identity user behind a professional, decided by the Catalog context. */
public interface ProfessionalUserQuery {

    /** Returns the user id of the professional, or empty when the professional does not exist. */
    Optional<UUID> userIdOf(UUID professionalId);
}