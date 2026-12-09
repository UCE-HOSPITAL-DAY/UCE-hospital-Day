package ec.edu.uce.hospitaldia.identity.infrastructure.web;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes the profile of the authenticated user (DP-288).
 *
 * <p>The data comes only from the access token that the resource server has already validated, so
 * web, desktop and mobile clients get the same response. The database is not queried here.
 */
@RestController
@RequestMapping("/api/v1/auth")
public class CurrentUserController {

    private static final String REALM_ACCESS_CLAIM = "realm_access";
    private static final String ROLES_KEY = "roles";

    /** Business roles from the specification; Keycloak's internal roles are left out. */
    private static final Set<String> BUSINESS_ROLES = Set.of("PATIENT", "PROFESSIONAL", "ADMIN");

    @GetMapping("/me")
    public CurrentUserResponse me(@AuthenticationPrincipal Jwt jwt) {
        return new CurrentUserResponse(
                jwt.getSubject(), fullName(jwt), jwt.getClaimAsString("email"), realmRoles(jwt));
    }

    private static String fullName(Jwt jwt) {
        String name = jwt.getClaimAsString("name");
        if (name != null) {
            return name;
        }
        String joined = Stream.of(jwt.getClaimAsString("given_name"), jwt.getClaimAsString("family_name"))
                .filter(Objects::nonNull)
                .collect(Collectors.joining(" "));
        return joined.isEmpty() ? null : joined;
    }

    private static List<String> realmRoles(Jwt jwt) {
        Map<String, Object> realmAccess = jwt.getClaimAsMap(REALM_ACCESS_CLAIM);
        if (realmAccess == null || !(realmAccess.get(ROLES_KEY) instanceof Collection<?> roles)) {
            return List.of();
        }
        return roles.stream().map(String::valueOf).filter(BUSINESS_ROLES::contains).toList();
    }
}
