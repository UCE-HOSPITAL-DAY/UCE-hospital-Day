package ec.edu.uce.hospitaldia.identity.application;

/**
 * Input for {@link SynchronizeUserProfile}: the claims of an already validated Keycloak token.
 *
 * @param keycloakSubject the {@code sub} claim that identifies the user
 * @param firstName the user's first name
 * @param lastName the user's last name
 * @param email the user's email address
 */
public record SynchronizeUserProfileCommand(
        String keycloakSubject, String firstName, String lastName, String email) {}
