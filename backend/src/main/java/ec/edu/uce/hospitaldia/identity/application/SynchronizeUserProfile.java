package ec.edu.uce.hospitaldia.identity.application;

import ec.edu.uce.hospitaldia.identity.domain.UserProfile;
import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates or refreshes the local profile of a user identified by the Keycloak subject.
 *
 * <p>The operation is idempotent: signing in several times reuses the existing profile, and the
 * profile is saved again only when the name or email changed.
 */
@Service
public class SynchronizeUserProfile {

    private final UserProfileRepository userProfileRepository;
    private final Clock clock;

    public SynchronizeUserProfile(UserProfileRepository userProfileRepository, Clock clock) {
        this.userProfileRepository = userProfileRepository;
        this.clock = clock;
    }

    @Transactional
    public UserProfile synchronize(SynchronizeUserProfileCommand command) {
        Objects.requireNonNull(command, "command must not be null");
        String subject = command.keycloakSubject();
        if (subject == null || subject.isBlank()) {
            throw new IllegalArgumentException("keycloakSubject must not be null or blank");
        }

        Optional<UserProfile> existing = userProfileRepository.findByKeycloakSubject(subject);
        if (existing.isEmpty()) {
            UserProfile created = new UserProfile(
                    UUID.randomUUID(),
                    subject,
                    command.firstName(),
                    command.lastName(),
                    command.email(),
                    true,
                    Instant.now(clock));
            userProfileRepository.save(created);
            return created;
        }

        UserProfile current = existing.get();
        UserProfile updated = new UserProfile(
                current.id(),
                current.keycloakSubject(),
                command.firstName(),
                command.lastName(),
                command.email(),
                current.active(),
                current.createdAt());
        if (updated.equals(current)) {
            return current;
        }
        userProfileRepository.save(updated);
        return updated;
    }
}
