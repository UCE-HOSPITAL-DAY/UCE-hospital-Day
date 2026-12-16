package ec.edu.uce.hospitaldia.identity.infrastructure.web;

import ec.edu.uce.hospitaldia.identity.application.StudentEligibilityQuery;
import ec.edu.uce.hospitaldia.identity.application.SynchronizeUserProfile;
import ec.edu.uce.hospitaldia.identity.application.SynchronizeUserProfileCommand;
import ec.edu.uce.hospitaldia.identity.domain.VerifiedEmail;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes the profile of the authenticated user (DP-288).
 *
 * <p>The response comes only from the access token that the resource server has already validated,
 * so web, desktop and mobile clients get the same response. Every client calls this endpoint after
 * signing in, so it also creates or refreshes the local profile in {@code identity.users} (DP-305).
 * The synchronization is idempotent: repeated calls keep a single profile.
 *
 * <p>It also tells the client whether the caller is a verified active student (DP-100). The answer is
 * computed for the token's own verified email, never from a client-supplied value, so a caller cannot
 * ask about someone else or claim the exemption.
 */
@RestController
@RequestMapping("/api/v1/auth")
public class CurrentUserController {

    private static final String REALM_ACCESS_CLAIM = "realm_access";
    private static final String ROLES_KEY = "roles";

    /** Business roles from the specification; Keycloak's internal roles are left out. */
    private static final Set<String> BUSINESS_ROLES = Set.of("PATIENT", "PROFESSIONAL", "ADMIN");

    private final SynchronizeUserProfile synchronizeUserProfile;
    private final StudentEligibilityQuery studentEligibility;

    public CurrentUserController(
            SynchronizeUserProfile synchronizeUserProfile, StudentEligibilityQuery studentEligibility) {
        this.synchronizeUserProfile = synchronizeUserProfile;
        this.studentEligibility = studentEligibility;
    }

    @GetMapping("/me")
    public CurrentUserResponse me(@AuthenticationPrincipal Jwt jwt) {
        Optional<VerifiedEmail> verifiedEmail = verifiedEmail(jwt);
        if (verifiedEmail.isPresent()) {
            synchronizeProfile(jwt);
        }
        boolean verifiedActiveStudent =
                verifiedEmail.map(studentEligibility::isVerifiedActiveStudent).orElse(false);
        return new CurrentUserResponse(
                jwt.getSubject(),
                fullName(jwt),
                jwt.getClaimAsString("email"),
                realmRoles(jwt),
                verifiedActiveStudent);
    }

    private static Optional<VerifiedEmail> verifiedEmail(Jwt jwt) {
        return VerifiedEmail.from(
                jwt.getClaimAsString("email"), Boolean.TRUE.equals(jwt.getClaimAsBoolean("email_verified")));
    }

    /**
     * Stores the profile of a token that carries a verified email (DP-27). Two first sign-ins of
     * the same user at the same time can both try to insert it; the unique subject rejects the second
     * one, which then retries once and reuses the profile that the first one created.
     */
    private void synchronizeProfile(Jwt jwt) {
        SynchronizeUserProfileCommand command = new SynchronizeUserProfileCommand(
                jwt.getSubject(),
                claimOrEmpty(jwt, "given_name"),
                claimOrEmpty(jwt, "family_name"),
                jwt.getClaimAsString("email"));
        try {
            synchronizeUserProfile.synchronize(command);
        } catch (DataIntegrityViolationException concurrentFirstSignIn) {
            synchronizeUserProfile.synchronize(command);
        }
    }

    private static String claimOrEmpty(Jwt jwt, String claim) {
        String value = jwt.getClaimAsString(claim);
        return value == null ? "" : value;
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