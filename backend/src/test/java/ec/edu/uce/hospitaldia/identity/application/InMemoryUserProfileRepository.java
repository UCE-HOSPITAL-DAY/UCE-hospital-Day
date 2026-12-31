package ec.edu.uce.hospitaldia.identity.application;

import ec.edu.uce.hospitaldia.identity.domain.UserProfile;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** In-memory fake of {@link UserProfileRepository} that counts calls to {@code save}. */
class InMemoryUserProfileRepository implements UserProfileRepository {

    private final Map<UUID, UserProfile> profiles = new LinkedHashMap<>();
    private int saveCount;

    @Override
    public Optional<UserProfile> findByKeycloakSubject(String keycloakSubject) {
        return profiles.values().stream()
                .filter(profile -> profile.keycloakSubject().equals(keycloakSubject))
                .findFirst();
    }

    @Override
    public List<UserProfile> findByIds(Collection<UUID> ids) {
        return profiles.values().stream().filter(profile -> ids.contains(profile.id())).toList();
    }

    @Override
    public void save(UserProfile userProfile) {
        saveCount++;
        profiles.put(userProfile.id(), userProfile);
    }

    Collection<UserProfile> profiles() {
        return profiles.values();
    }

    int saveCount() {
        return saveCount;
    }
}
