package ec.edu.uce.hospitaldia.shared.security;

/**
 * Business roles assigned in the Keycloak realm.
 *
 * <p>This is the single list of roles the backend authorizes. Spring Security checks each role as
 * the authority {@code ROLE_<name>}, so endpoints use {@code @PreAuthorize("hasRole('ADMIN')")}.
 */
public enum Role {
    PATIENT,
    PROFESSIONAL,
    ADMIN;

    private static final String AUTHORITY_PREFIX = "ROLE_";

    /** Returns the Spring Security authority for this role, for example {@code ROLE_ADMIN}. */
    public String authority() {
        return AUTHORITY_PREFIX + name();
    }
}
