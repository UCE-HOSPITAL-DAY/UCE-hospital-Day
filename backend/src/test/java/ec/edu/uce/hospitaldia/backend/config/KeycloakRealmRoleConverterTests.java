package ec.edu.uce.hospitaldia.backend.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.oauth2.jwt.Jwt;

class KeycloakRealmRoleConverterTests {

    private final KeycloakRealmRoleConverter converter = new KeycloakRealmRoleConverter();

    @Test
    void businessRolesBecomeRoleAuthorities() {
        Jwt jwt = jwtWithRealmRoles(List.of("PATIENT", "PROFESSIONAL", "ADMIN"));

        assertThat(authorities(jwt))
                .containsExactlyInAnyOrder("ROLE_PATIENT", "ROLE_PROFESSIONAL", "ROLE_ADMIN");
    }

    @Test
    void keycloakInternalRolesAreIgnored() {
        Jwt jwt = jwtWithRealmRoles(
                List.of("default-roles-uce-day-hospital", "offline_access", "uma_authorization"));

        assertThat(authorities(jwt)).isEmpty();
    }

    @Test
    void missingRealmAccessClaimGivesNoRoleAuthorities() {
        Jwt jwt = baseJwt().claim("scope", "openid").build();

        assertThat(authorities(jwt)).isEmpty();
    }

    @Test
    void realmAccessWithoutRolesGivesNoRoleAuthorities() {
        Jwt jwt = baseJwt().claim("realm_access", Map.of()).build();

        assertThat(authorities(jwt)).isEmpty();
    }

    @Test
    void mixedRolesKeepOnlyBusinessRoles() {
        Jwt jwt = jwtWithRealmRoles(
                List.of("offline_access", "PATIENT", "uma_authorization", "default-roles-uce-day-hospital"));

        assertThat(authorities(jwt)).containsExactly("ROLE_PATIENT");
    }

    private Collection<String> authorities(Jwt jwt) {
        Collection<GrantedAuthority> authorities = converter.convert(jwt);
        return AuthorityUtils.authorityListToSet(authorities);
    }

    private static Jwt jwtWithRealmRoles(List<String> roles) {
        return baseJwt().claim("realm_access", Map.of("roles", roles)).build();
    }

    private static Jwt.Builder baseJwt() {
        return Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .subject("kc-subject-1")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300));
    }
}
