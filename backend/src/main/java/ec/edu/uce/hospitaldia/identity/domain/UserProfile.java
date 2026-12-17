package ec.edu.uce.hospitaldia.identity.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Local profile of a user authenticated by Keycloak.
 *
 * <p>The profile is identified by the Keycloak subject ({@code sub} claim). Credentials stay in
 * Keycloak and are never part of this model.
 */
public record UserProfile(
        UUID id,
        String keycloakSubject,
        String firstName,
        String lastName,
        String email,
        boolean active,
        Instant createdAt) {

    public UserProfile {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(keycloakSubject, "keycloakSubject must not be null");
        if (keycloakSubject.isBlank()) {
            throw new IllegalArgumentException("keycloakSubject must not be blank");
        }
        Objects.requireNonNull(firstName, "firstName must not be null");
        Objects.requireNonNull(lastName, "lastName must not be null");
        Objects.requireNonNull(email, "email must not be null");
        Objects.requireNonNull(createdAt, "createdAt must not be null");
    }
}
