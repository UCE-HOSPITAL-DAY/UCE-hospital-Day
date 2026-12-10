package ec.edu.uce.hospitaldia.identity.infrastructure.web;

import java.util.List;

/**
 * Profile of the authenticated user, as read from the validated access token.
 *
 * @param id the token subject ({@code sub})
 * @param fullName the display name, or {@code null} if the token carries none
 * @param email the email address, or {@code null} if the token carries none
 * @param roles the Keycloak realm roles; empty, never {@code null}
 */
public record CurrentUserResponse(String id, String fullName, String email, List<String> roles) {}
