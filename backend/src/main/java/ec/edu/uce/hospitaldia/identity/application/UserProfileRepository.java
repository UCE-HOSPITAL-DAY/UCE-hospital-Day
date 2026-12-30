package ec.edu.uce.hospitaldia.identity.application;

import ec.edu.uce.hospitaldia.identity.domain.UserProfile;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Output port for storing and loading local user profiles. */
public interface UserProfileRepository {

    /** Returns the profile linked to the given Keycloak subject, if one exists. */
    Optional<UserProfile> findByKeycloakSubject(String keycloakSubject);

    /**
     * Inserts the profile, or updates it when a profile with the same id already exists. The
     * Keycloak subject and creation time of an existing profile are not changed.
     */
    void save(UserProfile userProfile);

    /** Returns the profiles with the given ids; unknown ids are skipped. */
    List<UserProfile> findByIds(Collection<UUID> ids);
}
