package ec.edu.uce.hospitaldia.identity.application;

import ec.edu.uce.hospitaldia.identity.domain.UserProfile;
import java.util.Optional;

/** Output port for storing and loading local user profiles. */
public interface UserProfileRepository {

    /** Returns the profile linked to the given Keycloak subject, if one exists. */
    Optional<UserProfile> findByKeycloakSubject(String keycloakSubject);

    /**
     * Inserts the profile, or updates it when a profile with the same id already exists. The
     * Keycloak subject and creation time of an existing profile are not changed.
     */
    void save(UserProfile userProfile);
}
