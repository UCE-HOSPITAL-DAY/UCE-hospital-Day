package ec.edu.uce.hospitaldia.identity.infrastructure.web;

import java.util.List;

/**
 * Profile of the authenticated user, as read from the validated access token.
 *
 * @param id the token subject ({@code sub})
 * @param fullName the display name, or {@code null} if the token carries none
 * @param email the email address, or {@code null} if the token carries none
 * @param roles the Keycloak realm roles; empty, never {@code null}
 * @param verifiedActiveStudent true when the token's verified email is on the active student roster
 *     (BR-33); false otherwise, including when the email is missing or unverified
 */
public record CurrentUserResponse(
        String id, String fullName, String email, List<String> roles, boolean verifiedActiveStudent) {}
