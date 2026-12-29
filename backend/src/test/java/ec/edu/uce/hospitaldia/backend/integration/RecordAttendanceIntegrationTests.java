package ec.edu.uce.hospitaldia.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import ec.edu.uce.hospitaldia.shared.security.Role;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Attendance through the HTTP endpoint with every real adapter on PostgreSQL 15 (BR-17). Only the
 * professional assigned to a CONFIRMED appointment records ATTENDED from its start or NO_SHOW from its
 * end; every rejected attempt leaves the appointment and its events untouched. Only synthetic users and
 * appointments are used.
 */
@SpringBootTest(classes = BackendApplication.class, properties = "spring.flyway.enabled=true")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(RecordAttendanceIntegrationTests.FixedClock.class)
@DirtiesContext
@Testcontainers
class RecordAttendanceIntegrationTests {

    private static final String ASSIGNED_SUBJECT = "kc-attendance-assigned";
    private static final String OTHER_SUBJECT = "kc-attendance-other";
    private static final String UNLINKED_SUBJECT = "kc-attendance-unlinked";
    /** Monday 2027-03-01, 08:20 in Guayaquil. */
    private static final Instant NOW = Instant.parse("2027-03-01T13:20:00Z");
    /** Started at 08:00 and ended at 08:15, so both results are allowed. */
    private static final Instant ENDED = Instant.parse("2027-03-01T13:00:00Z");
    /** Started at 08:15 and ends at 08:30, so only ATTENDED is allowed yet. */
    private static final Instant RUNNING = Instant.parse("2027-03-01T13:15:00Z");
    private static final Duration SLOT = Duration.ofMinutes(15);

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:15-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcClient jdbc;

    private final UUID careUnit = UUID.randomUUID();
    private final UUID assignedProfessional = UUID.randomUUID();
    private final UUID assignedUser = UUID.randomUUID();
    private final UUID patient = UUID.randomUUID();

    @BeforeEach
    void setUpTwoProfessionalsAndAPatient() {
        jdbc.sql("TRUNCATE scheduling.appointments, scheduling.appointment_events, identity.users").update();
        // The name is unique, and the catalog rows of earlier tests are kept.
        jdbc.sql("INSERT INTO catalog.care_units (id, name, type) VALUES (?, ?, 'MEDICAL')")
                .params(careUnit, "Medicina General " + careUnit).update();
        UUID otherUser = UUID.randomUUID();
        insertProfessional(assignedProfessional, assignedUser, "Dra. Andrea Salazar");
        insertProfessional(UUID.randomUUID(), otherUser, "Dr. Bruno Paredes");
        // Identity uses the same user id for the professional's account and the catalog record.
        insertUser(assignedUser, ASSIGNED_SUBJECT, "andrea.salazar@uce-demo.test");
        insertUser(otherUser, OTHER_SUBJECT, "bruno.paredes@uce-demo.test");
        insertUser(UUID.randomUUID(), UNLINKED_SUBJECT, "sin.registro@uce-demo.test");
        insertUser(patient, "kc-attendance-patient", "sofia.student@uce-demo.test");
    }

    @Test
    void theAssignedProfessionalRecordsAttendedFromTheStart() throws Exception {
        UUID appointment = insertAppointment(RUNNING, "CONFIRMED");

        record(appointment, "ATTENDED", signedIn(ASSIGNED_SUBJECT, Role.PROFESSIONAL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.appointmentId").value(appointment.toString()))
                .andExpect(jsonPath("$.status").value("ATTENDED"));

        assertThat(statusOf(appointment)).isEqualTo("ATTENDED");
        assertThat(eventsOf(appointment)).containsExactly("APPOINTMENT_ATTENDED " + assignedUser + " " + NOW);
    }

    @Test
    void theAssignedProfessionalRecordsNoShowFromTheEnd() throws Exception {
        UUID appointment = insertAppointment(ENDED, "CONFIRMED");

        record(appointment, "NO_SHOW", signedIn(ASSIGNED_SUBJECT, Role.PROFESSIONAL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("NO_SHOW"));

        assertThat(statusOf(appointment)).isEqualTo("NO_SHOW");
        assertThat(eventsOf(appointment)).containsExactly("APPOINTMENT_NO_SHOW " + assignedUser + " " + NOW);
    }

    @Test
    void anotherProfessionalIsForbiddenAndNothingChanges() throws Exception {
        UUID appointment = insertAppointment(ENDED, "CONFIRMED");

        record(appointment, "ATTENDED", signedIn(OTHER_SUBJECT, Role.PROFESSIONAL))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        assertUnchanged(appointment, "CONFIRMED");
    }

    @Test
    void anAccountWithoutAProfessionalRecordIsForbidden() throws Exception {
        UUID appointment = insertAppointment(ENDED, "CONFIRMED");

        record(appointment, "ATTENDED", signedIn(UNLINKED_SUBJECT, Role.PROFESSIONAL))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        assertUnchanged(appointment, "CONFIRMED");
    }

    @Test
    void patientsAndAdministratorsCannotRecordAttendance() throws Exception {
        UUID appointment = insertAppointment(ENDED, "CONFIRMED");

        for (Role role : List.of(Role.PATIENT, Role.ADMIN)) {
            record(appointment, "ATTENDED", signedIn(ASSIGNED_SUBJECT, role))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        }

        assertUnchanged(appointment, "CONFIRMED");
    }

    @Test
    void missingOrInvalidTokensAreUnauthorized() throws Exception {
        UUID appointment = insertAppointment(ENDED, "CONFIRMED");

        mockMvc.perform(request(appointment, "ATTENDED")).andExpect(status().isUnauthorized());
        mockMvc.perform(request(appointment, "ATTENDED").header(HttpHeaders.AUTHORIZATION, "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized());

        assertUnchanged(appointment, "CONFIRMED");
    }

    @ParameterizedTest
    @ValueSource(strings = {"PENDING", "CANCELLED", "ATTENDED", "NO_SHOW"})
    void onlyAConfirmedAppointmentTakesAnAttendanceResult(String current) throws Exception {
        UUID appointment = insertAppointment(ENDED, current);

        record(appointment, "NO_SHOW", signedIn(ASSIGNED_SUBJECT, Role.PROFESSIONAL))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("APPOINTMENT_NOT_CONFIRMED"));

        assertUnchanged(appointment, current);
    }

    @Test
    void aRecordedResultIsFinal() throws Exception {
        UUID appointment = insertAppointment(ENDED, "CONFIRMED");
        record(appointment, "ATTENDED", signedIn(ASSIGNED_SUBJECT, Role.PROFESSIONAL)).andExpect(status().isOk());

        record(appointment, "NO_SHOW", signedIn(ASSIGNED_SUBJECT, Role.PROFESSIONAL))
                .andExpect(status().isConflict());

        assertThat(statusOf(appointment)).isEqualTo("ATTENDED");
        assertThat(eventsOf(appointment)).hasSize(1);
    }

    /** 09:00 has not started yet, and 08:15 has started but not ended at 08:20. */
    @ParameterizedTest
    @CsvSource({"2027-03-01T14:00:00Z, ATTENDED", "2027-03-01T14:00:00Z, NO_SHOW", "2027-03-01T13:15:00Z, NO_SHOW"})
    void itIsTooEarlyBeforeTheStartOrTheEnd(Instant start, String outcome) throws Exception {
        UUID appointment = insertAppointment(start, "CONFIRMED");

        record(appointment, outcome, signedIn(ASSIGNED_SUBJECT, Role.PROFESSIONAL))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.code").value("ATTENDANCE_TOO_EARLY"));

        assertUnchanged(appointment, "CONFIRMED");
    }

    @Test
    void anUnknownAppointmentIsNotFound() throws Exception {
        record(UUID.randomUUID(), "ATTENDED", signedIn(ASSIGNED_SUBJECT, Role.PROFESSIONAL))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void aResultOtherThanAttendedOrNoShowIsMalformed() throws Exception {
        UUID appointment = insertAppointment(ENDED, "CONFIRMED");

        record(appointment, "CANCELLED", signedIn(ASSIGNED_SUBJECT, Role.PROFESSIONAL))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));

        assertUnchanged(appointment, "CONFIRMED");
    }

    private ResultActions record(UUID appointment, String outcome, RequestPostProcessor user) throws Exception {
        return mockMvc.perform(request(appointment, outcome).with(user));
    }

    private static MockHttpServletRequestBuilder request(UUID appointment, String outcome) {
        return patch("/api/v1/appointments/" + appointment + "/status")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\": \"" + outcome + "\"}");
    }

    private void assertUnchanged(UUID appointment, String expectedStatus) {
        assertThat(statusOf(appointment)).isEqualTo(expectedStatus);
        assertThat(eventsOf(appointment)).isEmpty();
    }

    private String statusOf(UUID appointment) {
        return jdbc.sql("SELECT status FROM scheduling.appointments WHERE id = ?")
                .params(appointment).query(String.class).single();
    }

    private List<String> eventsOf(UUID appointment) {
        return jdbc.sql("SELECT event_type, actor_id, occurred_at FROM scheduling.appointment_events"
                        + " WHERE appointment_id = ?")
                .params(appointment)
                .query((rs, rowNum) -> rs.getString("event_type") + " " + rs.getObject("actor_id", UUID.class)
                        + " " + rs.getObject("occurred_at", OffsetDateTime.class).toInstant())
                .list();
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

    private UUID insertAppointment(Instant start, String status) {
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO scheduling.appointments
                    (id, patient_id, professional_id, care_unit_id, start_time, end_time, status, billing_mode)
                VALUES (?, ?, ?, ?, ?, ?, ?, 'FREE_STUDENT')
                """).params(id, patient, assignedProfessional, careUnit, utc(start), utc(start.plus(SLOT)), status)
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
