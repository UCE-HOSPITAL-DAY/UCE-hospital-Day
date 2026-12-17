package ec.edu.uce.hospitaldia.identity.infrastructure.web;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import ec.edu.uce.hospitaldia.identity.application.StudentEligibilityQuery;
import ec.edu.uce.hospitaldia.identity.application.SynchronizeUserProfile;
import ec.edu.uce.hospitaldia.identity.application.SynchronizeUserProfileCommand;
import ec.edu.uce.hospitaldia.identity.domain.VerifiedEmail;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * Checks {@code GET /api/v1/auth/me} without Keycloak: validated tokens are simulated with
 * {@code jwt()}, and invalid ones are rejected before any key is fetched. The profile
 * synchronization is mocked here; its database behaviour is covered by CurrentUserProfileSyncTests.
 */
@SpringBootTest(classes = BackendApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CurrentUserControllerTests {

    private static final String ME_PATH = "/api/v1/auth/me";
    private static final String SUBJECT = "6f1c2a4e-1b2d-4c3e-9f80-1234567890ab";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SynchronizeUserProfile synchronizeUserProfile;

    @MockitoBean
    private StudentEligibilityQuery studentEligibility;

    @Test
    void verifiedEmailSynchronizesTheProfileFromTheClaims() throws Exception {
        mockMvc.perform(get(ME_PATH).with(jwt().jwt(token -> token
                        .subject(SUBJECT)
                        .claim("given_name", "Ana")
                        .claim("family_name", "Torres")
                        .claim("email", "ana.torres@example.com")
                        .claim("email_verified", true))))
                .andExpect(status().isOk());

        verify(synchronizeUserProfile).synchronize(
                new SynchronizeUserProfileCommand(SUBJECT, "Ana", "Torres", "ana.torres@example.com"));
    }

    @Test
    void unverifiedEmailIsNotSynchronized() throws Exception {
        mockMvc.perform(get(ME_PATH).with(jwt().jwt(token -> token
                        .subject(SUBJECT)
                        .claim("email", "ana.torres@example.com")
                        .claim("email_verified", false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("ana.torres@example.com"));

        verify(synchronizeUserProfile, never()).synchronize(any());
    }

    @Test
    void missingEmailIsNotSynchronized() throws Exception {
        mockMvc.perform(get(ME_PATH).with(jwt().jwt(token -> token.subject(SUBJECT))))
                .andExpect(status().isOk());

        verify(synchronizeUserProfile, never()).synchronize(any());
    }

    @Test
    void concurrentFirstSignInRetriesOnceInsteadOfFailing() throws Exception {
        given(synchronizeUserProfile.synchronize(any()))
                .willThrow(new DuplicateKeyException("uk_users_keycloak_subject"))
                .willReturn(null);

        mockMvc.perform(get(ME_PATH).with(jwt().jwt(token -> token
                        .subject(SUBJECT)
                        .claim("email", "ana.torres@example.com")
                        .claim("email_verified", true))))
                .andExpect(status().isOk());

        verify(synchronizeUserProfile, times(2)).synchronize(any());
    }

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
                          "roles": ["PATIENT"],
                          "verifiedActiveStudent": false
                        }
                        """.formatted(SUBJECT), true));
    }

    @Test
    void verifiedEmailOnTheRosterMarksTheUserAsActiveStudent() throws Exception {
        given(studentEligibility.isVerifiedActiveStudent(verified("sofia.student@uce-demo.test"))).willReturn(true);

        mockMvc.perform(get(ME_PATH).with(verifiedToken("  Sofia.Student@UCE-Demo.test ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verifiedActiveStudent").value(true));
    }

    @Test
    void verifiedEmailOutsideTheRosterIsNotAnActiveStudent() throws Exception {
        mockMvc.perform(get(ME_PATH).with(verifiedToken("mateo.employee@uce-demo.test")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verifiedActiveStudent").value(false));
    }

    @Test
    void unverifiedEmailIsNeverCheckedAgainstTheRoster() throws Exception {
        given(studentEligibility.isVerifiedActiveStudent(any())).willReturn(true);

        mockMvc.perform(get(ME_PATH).with(jwt().jwt(token -> token
                        .subject(SUBJECT)
                        .claim("email", "sofia.student@uce-demo.test")
                        .claim("email_verified", false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verifiedActiveStudent").value(false));

        verify(studentEligibility, never()).isVerifiedActiveStudent(any());
    }

    @Test
    void roleAndClientClaimsDoNotGrantTheStudentExemption() throws Exception {
        mockMvc.perform(get(ME_PATH).with(jwt().jwt(token -> token
                        .subject(SUBJECT)
                        .claim("verifiedActiveStudent", true)
                        .claim("student", true)
                        .claim("realm_access", Map.of("roles", List.of("PATIENT", "ADMIN"))))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verifiedActiveStudent").value(false));

        verify(studentEligibility, never()).isVerifiedActiveStudent(any());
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

    private static VerifiedEmail verified(String email) {
        return VerifiedEmail.from(email, true).orElseThrow();
    }

    private static RequestPostProcessor verifiedToken(String email) {
        return jwt().jwt(token -> token.subject(SUBJECT).claim("email", email).claim("email_verified", true));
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