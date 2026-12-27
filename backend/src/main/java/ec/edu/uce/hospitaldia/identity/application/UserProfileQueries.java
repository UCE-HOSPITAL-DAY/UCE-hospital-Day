package ec.edu.uce.hospitaldia.identity.application;

import ec.edu.uce.hospitaldia.identity.domain.UserProfile;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Public read-only queries over the local user profiles. Other contexts get only the id, never the
 * personal data. They do not create a profile: {@link SynchronizeUserProfile} does.
 */
@Service
public class UserProfileQueries {

    private final UserProfileRepository userProfileRepository;

    public UserProfileQueries(UserProfileRepository userProfileRepository) {
        this.userProfileRepository = userProfileRepository;
    }

    /** Returns the local id of the user with the given Keycloak subject, if they have a profile. */
    @Transactional(readOnly = true)
    public Optional<UUID> userIdOf(String keycloakSubject) {
        Objects.requireNonNull(keycloakSubject, "keycloakSubject must not be null");
        return userProfileRepository.findByKeycloakSubject(keycloakSubject).map(UserProfile::id);
    }
}
