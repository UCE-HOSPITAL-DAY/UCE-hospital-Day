package ec.edu.uce.hospitaldia.identity.infrastructure.web;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Checks {@code GET /api/v1/auth/me} without Keycloak: validated tokens are simulated with
 * {@code jwt()}, and invalid ones are rejected before any key is fetched.
 */
@SpringBootTest(classes = BackendApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CurrentUserControllerTests {

    private static final String ME_PATH = "/api/v1/auth/me";
    private static final String SUBJECT = "6f1c2a4e-1b2d-4c3e-9f80-1234567890ab";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void validTokenReturnsProfileFromClaims() throws Exception {
        mockMvc.perform(get(ME_PATH).with(jwt().jwt(token -> token
                        .subject(SUBJECT)
                        .claim("name", "Ana Torres")
                        .claim("email", "ana.torres@example.com")
                        .claim("realm_access", Map.of("roles", List.of(
                                "default-roles-uce-day-hospital", "PATIENT", "offline_access"))))))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {
                          "id": "%s",
                          "fullName": "Ana Torres",
                          "email": "ana.torres@example.com",
                          "roles": ["PATIENT"]
                        }
                        """.formatted(SUBJECT), true));
    }

    @Test
    void businessRolesKeepTokenOrderAndInternalRolesAreDropped() throws Exception {
        mockMvc.perform(get(ME_PATH).with(jwt().jwt(token -> token
                        .subject(SUBJECT)
                        .claim("realm_access", Map.of("roles", List.of(
                                "ADMIN", "uma_authorization", "PROFESSIONAL", "offline_access"))))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles", contains("ADMIN", "PROFESSIONAL")));
    }

    @Test
    void rolesAreEmptyWhenTokenHasOnlyInternalRoles() throws Exception {
        mockMvc.perform(get(ME_PATH).with(jwt().jwt(token -> token
                        .subject(SUBJECT)
                        .claim("realm_access", Map.of("roles", List.of(
                                "default-roles-uce-day-hospital", "offline_access", "uma_authorization"))))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles", empty()));
    }

    @Test
    void fullNameIsBuiltFromGivenAndFamilyNameWhenNameClaimIsMissing() throws Exception {
        mockMvc.perform(get(ME_PATH).with(jwt().jwt(token -> token
                        .subject(SUBJECT)
                        .claim("given_name", "Ana")
                        .claim("family_name", "Torres"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Ana Torres"));
    }

    @Test
    void rolesAreEmptyWhenRealmAccessIsMissing() throws Exception {
        mockMvc.perform(get(ME_PATH).with(jwt().jwt(token -> token.subject(SUBJECT))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles").isArray())
                .andExpect(jsonPath("$.roles", empty()));
    }

    @Test
    void missingTokenReturns401() throws Exception {
        mockMvc.perform(get(ME_PATH))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, startsWith("Bearer")));
    }

    @Test
    void invalidTokenReturns401() throws Exception {
        mockMvc.perform(get(ME_PATH).header(HttpHeaders.AUTHORIZATION, "Bearer abc"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, startsWith("Bearer")));
    }
}
