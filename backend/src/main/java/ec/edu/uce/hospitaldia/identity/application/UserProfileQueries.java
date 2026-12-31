package ec.edu.uce.hospitaldia.identity.application;

import ec.edu.uce.hospitaldia.identity.domain.UserProfile;
import java.util.Collection;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Public read-only queries over the local user profiles. Other contexts get only the id; the one
 * exception is {@link #contactsOf}, the name and email that an administrator needs to contact a
 * patient (BR-14). They do not create a profile: {@link SynchronizeUserProfile} does.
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

    /**
     * Returns the name and email of the given users, keyed by id; unknown ids are left out. Only for
     * administrative screens: the caller must restrict it to ADMIN.
     */
    @Transactional(readOnly = true)
    public Map<UUID, UserContact> contactsOf(Collection<UUID> userIds) {
        Objects.requireNonNull(userIds, "userIds must not be null");
        if (userIds.isEmpty()) {
            return Map.of();
        }
        return userProfileRepository.findByIds(userIds).stream().collect(Collectors.toMap(
                UserProfile::id,
                profile -> new UserContact(profile.firstName() + " " + profile.lastName(), profile.email())));
    }
}
