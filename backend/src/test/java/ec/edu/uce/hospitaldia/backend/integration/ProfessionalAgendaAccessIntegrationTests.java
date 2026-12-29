package ec.edu.uce.hospitaldia.backend.integration;

import static org.hamcrest.Matchers.contains;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import ec.edu.uce.hospitaldia.shared.security.Role;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * The professional's agenda through the HTTP endpoint with every real adapter on PostgreSQL 15. The
 * backend finds the professional from the token subject, so a professional only ever sees their own
 * appointments. Only synthetic users and appointments are used.
 */
@SpringBootTest(classes = BackendApplication.class, properties = "spring.flyway.enabled=true")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ProfessionalAgendaAccessIntegrationTests.FixedClock.class)
@DirtiesContext
@Testcontainers
class ProfessionalAgendaAccessIntegrationTests {

    private static final String AGENDA = "/api/v1/professionals/me/appointments";
    private static final String PROFESSIONAL_SUBJECT = "kc-agenda-professional";
    private static final String UNLINKED_SUBJECT = "kc-agenda-unlinked";
    /** Monday 2027-03-01, 08:20 in Guayaquil. */
    private static final Instant NOW = Instant.parse("2027-03-01T13:20:00Z");
    /** Monday 2027-03-01, 08:00 in Guayaquil. */
    private static final Instant MONDAY_EIGHT = Instant.parse("2027-03-01T13:00:00Z");
    private static final Duration SLOT = Duration.ofMinutes(15);

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:15-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcClient jdbc;

    private final UUID careUnit = UUID.randomUUID();
    private final UUID professional = UUID.randomUUID();
    private final UUID otherProfessional = UUID.randomUUID();
    private final UUID professionalUser = UUID.randomUUID();
    private final UUID patient = UUID.randomUUID();

    private UUID attended;
    private UUID confirmed;
    private UUID cancelled;
    private UUID pending;
    private UUID lateMonday;
    private UUID tuesday;

    @BeforeEach
    void setUpTwoProfessionalsWithAppointments() {
        jdbc.sql("TRUNCATE scheduling.appointments, identity.users").update();
        // The name is unique, and the catalog rows of earlier tests are kept.
        jdbc.sql("INSERT INTO catalog.care_units (id, name, type) VALUES (?, ?, 'MEDICAL')")
                .params(careUnit, "Medicina General " + careUnit).update();
        insertProfessional(professional, professionalUser, "Dra. Andrea Salazar");
        insertProfessional(otherProfessional, UUID.randomUUID(), "Dr. Bruno Paredes");
        // Identity uses the same user id for the professional's account and the catalog record.
        insertUser(professionalUser, PROFESSIONAL_SUBJECT, "andrea.salazar@uce-demo.test");
        insertUser(UUID.randomUUID(), UNLINKED_SUBJECT, "sin.registro@uce-demo.test");
        insertUser(patient, "kc-agenda-patient", "sofia.student@uce-demo.test");

        attended = insertAppointment(professional, MONDAY_EIGHT, "ATTENDED");
        confirmed = insertAppointment(professional, MONDAY_EIGHT.plus(SLOT), "CONFIRMED");
        cancelled = insertAppointment(professional, MONDAY_EIGHT.plus(Duration.ofHours(1)), "CANCELLED");
        pending = insertAppointment(professional, MONDAY_EIGHT.plus(Duration.ofHours(2)), "PENDING");
        // 22:45 on Monday in Guayaquil is already Tuesday in UTC.
        lateMonday = insertAppointment(professional, Instant.parse("2027-03-02T03:45:00Z"), "CONFIRMED");
        tuesday = insertAppointment(professional, MONDAY_EIGHT.plus(Duration.ofDays(1)), "CONFIRMED");
        insertAppointment(otherProfessional, MONDAY_EIGHT.plus(SLOT.multipliedBy(2)), "CONFIRMED");
    }

    @Test
    void theAgendaHasOnlyTheProfessionalsOwnAppointmentsOfTheGuayaquilDay() throws Exception {
        agenda("2027-03-01")
                .andExpect(jsonPath("$[*].appointmentId").value(contains(ids(attended, confirmed, cancelled,
                        pending, lateMonday))))
                .andExpect(jsonPath("$[*].status")
                        .value(contains("ATTENDED", "CONFIRMED", "CANCELLED", "PENDING", "CONFIRMED")))
                .andExpect(jsonPath("$[*].professionalId").value(contains(ids(professional, professional,
                        professional, professional, professional))));
        agenda("2027-03-02").andExpect(jsonPath("$[*].appointmentId").value(contains(ids(tuesday))));
    }

    @Test
    void withoutADateTheAgendaIsTodayInGuayaquil() throws Exception {
        mockMvc.perform(get(AGENDA).with(signedIn(PROFESSIONAL_SUBJECT, Role.PROFESSIONAL)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].appointmentId").value(contains(ids(attended, confirmed, cancelled,
                        pending, lateMonday))));
    }

    @Test
    void anAccountWithoutAProfessionalRecordGetsAnEmptyAgenda() throws Exception {
        mockMvc.perform(get(AGENDA).param("date", "2027-03-01").with(signedIn(UNLINKED_SUBJECT, Role.PROFESSIONAL)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"PATIENT", "ADMIN"})
    void theAgendaIsOnlyForProfessionals(Role role) throws Exception {
        mockMvc.perform(get(AGENDA).with(signedIn(PROFESSIONAL_SUBJECT, role)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void theSubjectAloneIsNotEnoughWithoutARole() throws Exception {
        mockMvc.perform(get(AGENDA).with(jwt().jwt(token -> token.subject(PROFESSIONAL_SUBJECT))))
                .andExpect(status().isForbidden());
    }

    @Test
    void missingOrInvalidTokensAreUnauthorized() throws Exception {
        mockMvc.perform(get(AGENDA)).andExpect(status().isUnauthorized());
        mockMvc.perform(get(AGENDA).header(HttpHeaders.AUTHORIZATION, "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void aDateThatIsNotIsoReturns400() throws Exception {
        mockMvc.perform(get(AGENDA).param("date", "01/03/2027").with(signedIn(PROFESSIONAL_SUBJECT, Role.PROFESSIONAL)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    }

    private ResultActions agenda(String date) throws Exception {
        return mockMvc.perform(get(AGENDA).param("date", date).with(signedIn(PROFESSIONAL_SUBJECT, Role.PROFESSIONAL)))
                .andExpect(status().isOk());
    }

    private static String[] ids(UUID... ids) {
        return Arrays.stream(ids).map(UUID::toString).toArray(String[]::new);
    }

    private static RequestPostProcessor signedIn(String subject, Role role) {
        return jwt().jwt(token -> token.subject(subject)).authorities(new SimpleGrantedAuthority(role.authority()));
    }

    private void insertProfessional(UUID id, UUID userId, String name) {
        jdbc.sql("""
                INSERT INTO catalog.professionals (id, user_id, care_unit_id, display_name)
                VALUES (?, ?, ?, ?)
                """).params(id, userId, careUnit, name).update();
    }

    private void insertUser(UUID id, String subject, String email) {
        jdbc.sql("""
                INSERT INTO identity.users (id, keycloak_subject, first_name, last_name, email)
                VALUES (?, ?, 'Usuario', 'Demo', ?)
                """).params(id, subject, email).update();
    }

    private UUID insertAppointment(UUID professionalId, Instant start, String status) {
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO scheduling.appointments
                    (id, patient_id, professional_id, care_unit_id, start_time, end_time, status, billing_mode)
                VALUES (?, ?, ?, ?, ?, ?, ?, 'FREE_STUDENT')
                """).params(id, patient, professionalId, careUnit, utc(start), utc(start.plus(SLOT)), status)
                .update();
        return id;
    }

    private static Object utc(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }

    static class FixedClock {

        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(NOW, ZoneOffset.UTC);
        }
    }
}
