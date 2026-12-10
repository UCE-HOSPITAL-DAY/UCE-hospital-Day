package ec.edu.uce.hospitaldia.backend.config;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Checks that {@code @PreAuthorize} rules use the roles mapped from Keycloak tokens. The {@code jwt()}
 * post-processor is given the real {@link KeycloakRealmRoleConverter} so the mapping is exercised.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RoleBasedAuthorizationTests {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void adminRoleIsAllowed() throws Exception {
        mockMvc.perform(get(AdminOnlyTestController.PATH).with(jwtWithRealmRoles("ADMIN")))
                .andExpect(status().isOk());
    }

    @Test
    void patientRoleIsForbidden() throws Exception {
        mockMvc.perform(get(AdminOnlyTestController.PATH).with(jwtWithRealmRoles("PATIENT")))
                .andExpect(status().isForbidden());
    }

    @Test
    void missingTokenIsUnauthorized() throws Exception {
        mockMvc.perform(get(AdminOnlyTestController.PATH)).andExpect(status().isUnauthorized());
    }

    private static JwtRequestPostProcessor jwtWithRealmRoles(String... roles) {
        return jwt().jwt(token -> token.claim("realm_access", Map.of("roles", List.of(roles))))
                .authorities(new KeycloakRealmRoleConverter());
    }
}
