package ec.edu.uce.hospitaldia.identity.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Checks against a real PostgreSQL that {@code GET /api/v1/auth/me} stores the local profile in
 * {@code identity.users} (DP-305). Each test is rolled back, so its rows do not leak.
 */
@SpringBootTest(classes = BackendApplication.class, properties = "spring.flyway.enabled=true")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers
@Transactional
class CurrentUserProfileSyncTests {

    private static final String ME_PATH = "/api/v1/auth/me";
    private static final String SUBJECT = "kc-sync-subject-1";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:15-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcClient jdbc;

    @Test
    void repeatedSignInsKeepASingleProfile() throws Exception {
        mockMvc.perform(get(ME_PATH).with(token("Ana", "ana.torres@example.com"))).andExpect(status().isOk());
        mockMvc.perform(get(ME_PATH).with(token("Ana", "ana.torres@example.com"))).andExpect(status().isOk());

        assertThat(profilesOf(SUBJECT)).isEqualTo(1L);
        Map<String, Object> row = jdbc.sql(
                        "SELECT first_name, last_name, email FROM identity.users WHERE keycloak_subject = :subject")
                .param("subject", SUBJECT)
                .query()
                .singleRow();
        assertThat(row).containsEntry("first_name", "Ana")
                .containsEntry("last_name", "Torres")
                .containsEntry("email", "ana.torres@example.com");
    }

    @Test
    void changedNameOrEmailUpdatesTheSameProfile() throws Exception {
        mockMvc.perform(get(ME_PATH).with(token("Ana", "ana.torres@example.com"))).andExpect(status().isOk());
        mockMvc.perform(get(ME_PATH).with(token("Ana Maria", "ana.maria@example.com"))).andExpect(status().isOk());

        assertThat(profilesOf(SUBJECT)).isEqualTo(1L);
        String email = jdbc.sql("SELECT email FROM identity.users WHERE keycloak_subject = :subject")
                .param("subject", SUBJECT)
                .query(String.class)
                .single();
        assertThat(email).isEqualTo("ana.maria@example.com");
    }

    @Test
    void unverifiedEmailStoresNothing() throws Exception {
        mockMvc.perform(get(ME_PATH).with(jwt().jwt(jwt -> jwt
                        .subject(SUBJECT)
                        .claim("email", "ana.torres@example.com")
                        .claim("email_verified", false))))
                .andExpect(status().isOk());

        assertThat(profilesOf(SUBJECT)).isZero();
    }

    private long profilesOf(String subject) {
        return jdbc.sql("SELECT count(*) FROM identity.users WHERE keycloak_subject = :subject")
                .param("subject", subject)
                .query(Long.class)
                .single();
    }

    private static JwtRequestPostProcessor token(String givenName, String email) {
        return jwt().jwt(jwt -> jwt
                .subject(SUBJECT)
                .claim("given_name", givenName)
                .claim("family_name", "Torres")
                .claim("email", email)
                .claim("email_verified", true));
    }
}