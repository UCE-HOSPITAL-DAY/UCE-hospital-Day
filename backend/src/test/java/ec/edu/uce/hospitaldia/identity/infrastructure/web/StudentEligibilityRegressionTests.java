package ec.edu.uce.hospitaldia.identity.infrastructure.web;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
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
 * Regression matrix for the student eligibility result of {@code GET /api/v1/auth/me} (BR-33,
 * DP-101; acceptance tests AT-31, AT-32 and AT-34). It runs the real stack against PostgreSQL with
 * the synthetic roster from {@code db/demo}, so a change in any layer breaks a case here. The Surefire
 * report of this class under {@code backend/target/surefire-reports} is the run evidence.
 */
@SpringBootTest(classes = BackendApplication.class, properties = {
        "spring.flyway.enabled=true",
        "spring.flyway.locations=classpath:db/migration,classpath:db/demo"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers
@Transactional
class StudentEligibilityRegressionTests {

    private static final String ME_PATH = "/api/v1/auth/me";
    private static final String SUBJECT = "kc-eligibility-subject-1";
    private static final List<String> PATIENT = List.of("PATIENT");

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:15-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcClient jdbc;

    static Stream<Arguments> scenarios() {
        return Stream.of(
                Arguments.of("verified active student", "sofia.student@uce-demo.test", true, PATIENT, true),
                Arguments.of("active student who is also an employee keeps the exemption",
                        "lucia.student.employee@uce-demo.test", true, List.of("PATIENT", "PROFESSIONAL"), true),
                Arguments.of("active student with another capitalization",
                        "Sofia.Student@UCE-Demo.test", true, PATIENT, true),
                Arguments.of("employee without roster match", "mateo.employee@uce-demo.test", true,
                        List.of("PROFESSIONAL"), false),
                Arguments.of("institutional domain without roster match", "no.listado@uce.edu.ec", true, PATIENT, false),
                Arguments.of("personal email", "sofia.student@gmail.com", true, PATIENT, false),
                Arguments.of("unverified email of an active student", "sofia.student@uce-demo.test", false, PATIENT,
                        false));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("scenarios")
    void eligibilityFollowsTheRosterAndTheVerifiedEmail(
            String scenario, String email, boolean emailVerified, List<String> roles, boolean expected)
            throws Exception {
        mockMvc.perform(get(ME_PATH).with(token(email, emailVerified, roles)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verifiedActiveStudent").value(expected));
    }

    @Test
    void inactiveRosterEntryIsNotEligible() throws Exception {
        jdbc.sql("INSERT INTO identity.student_roster (email, active) VALUES ('ex.student@uce-demo.test', FALSE)")
                .update();

        mockMvc.perform(get(ME_PATH).with(token("ex.student@uce-demo.test", true, PATIENT)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verifiedActiveStudent").value(false));
    }

    @Test
    void eligibilityClaimsSentByTheClientAreIgnored() throws Exception {
        Map<String, Object> forged = Map.of("verifiedActiveStudent", true, "student", true);

        mockMvc.perform(get(ME_PATH).with(token("mateo.employee@uce-demo.test", true, PATIENT, forged)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verifiedActiveStudent").value(false));
    }

    private static JwtRequestPostProcessor token(String email, boolean emailVerified, List<String> roles) {
        return token(email, emailVerified, roles, Map.of());
    }

    private static JwtRequestPostProcessor token(
            String email, boolean emailVerified, List<String> roles, Map<String, Object> extraClaims) {
        return jwt().jwt(jwt -> jwt
                .subject(SUBJECT)
                .claim("email", email)
                .claim("email_verified", emailVerified)
                .claim("realm_access", Map.of("roles", roles))
                .claims(claims -> claims.putAll(extraClaims)));
    }
}
