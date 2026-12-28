package ec.edu.uce.hospitaldia.backend.integration;

import static org.hamcrest.Matchers.contains;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import ec.edu.uce.hospitaldia.shared.security.Role;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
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
 * Appointment reads through the HTTP endpoints with every real adapter on PostgreSQL 15. The backend
 * decides who may read from the token subject (BR-16, AT-22), so hiding a screen in the frontend is
 * never the only protection. Only synthetic users and appointments are used.
 */
@SpringBootTest(classes = BackendApplication.class, properties = "spring.flyway.enabled=true")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext
@Testcontainers
class AppointmentReadAccessIntegrationTests {

    private static final String HISTORY = "/api/v1/appointments/me";
    private static final String DETAIL = "/api/v1/appointments/";
    private static final String PATIENT_SUBJECT = "kc-read-patient";
    private static final String OTHER_PATIENT_SUBJECT = "kc-read-other-patient";
    private static final String PROFESSIONAL_SUBJECT = "kc-read-professional";
    private static final Map<Role, String> SUBJECTS = Map.of(
            Role.PATIENT, PATIENT_SUBJECT, Role.PROFESSIONAL, PROFESSIONAL_SUBJECT, Role.ADMIN, "kc-read-admin");
    /** Monday 08:00 in Guayaquil. */
    private static final Instant EIGHT = Instant.parse("2027-03-01T13:00:00Z");
    private static final Duration SLOT = Duration.ofMinutes(15);
    private static final String OWN = "patient's";
    private static final String OTHER = "other patient's";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:15-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcClient jdbc;

    private final UUID careUnit = UUID.randomUUID();
    private final UUID assignedProfessional = UUID.randomUUID();
    private final UUID otherProfessional = UUID.randomUUID();
    private final UUID patient = UUID.randomUUID();
    private final UUID otherPatient = UUID.randomUUID();
    private final UUID professionalUser = UUID.randomUUID();

    /** The patient's appointments, from the earliest start to the latest. */
    private final List<UUID> own = new ArrayList<>();
    private UUID otherPatientAppointment;

    @BeforeEach
    void setUpTwoPatientsAndTwoProfessionals() {
        jdbc.sql("TRUNCATE scheduling.appointments, identity.users").update();
        // The name is unique, and the catalog rows of earlier tests are kept.
        jdbc.sql("INSERT INTO catalog.care_units (id, name, type) VALUES (?, ?, 'MEDICAL')")
                .params(careUnit, "Medicina General " + careUnit).update();
        insertProfessional(assignedProfessional, professionalUser, "Dra. Andrea Salazar");
        insertProfessional(otherProfessional, UUID.randomUUID(), "Dr. Bruno Paredes");
        insertUser(patient, PATIENT_SUBJECT, "sofia.student@uce-demo.test");
        insertUser(otherPatient, OTHER_PATIENT_SUBJECT, "mateo.employee@uce-demo.test");
        // Identity uses the same user id for the professional's account and the catalog record.
        insertUser(professionalUser, PROFESSIONAL_SUBJECT, "andrea.salazar@uce-demo.test");

        own.clear();
        List<String> statuses = List.of("ATTENDED", "NO_SHOW", "CANCELLED", "CONFIRMED", "PENDING");
        for (int slot = 0; slot < statuses.size(); slot++) {
            own.add(insertAppointment(patient, assignedProfessional, slot, statuses.get(slot)));
        }
        otherPatientAppointment = insertAppointment(otherPatient, otherProfessional, 0, "CONFIRMED");
    }

    @Test
    void theHistoryHasOnlyThePatientsOwnAppointmentsOnStablePages() throws Exception {
        history(0, 2).andExpect(jsonPath("$.items[*].appointmentId").value(contains(ownIds(4, 3))));
        history(1, 2).andExpect(jsonPath("$.items[*].appointmentId").value(contains(ownIds(2, 1))));
        history(2, 2).andExpect(jsonPath("$.items[*].appointmentId").value(contains(ownIds(0))));
        history(3, 2).andExpect(jsonPath("$.items").isEmpty());
    }

    @Test
    void theHistoryKeepsAttendedNoShowAndCancelledAppointments() throws Exception {
        history(0, 10).andExpect(jsonPath("$.items[*].status")
                .value(contains("PENDING", "CONFIRMED", "CANCELLED", "NO_SHOW", "ATTENDED")));
    }

    @Test
    void readsReturnTheScheduleStoredAfterAnUpdate() throws Exception {
        UUID moved = own.get(3);
        Instant start = EIGHT.plus(SLOT.multipliedBy(8));
        jdbc.sql("""
                UPDATE scheduling.appointments
                SET start_time = ?, end_time = ?, schedule_revision = schedule_revision + 1, updated_at = now()
                WHERE id = ?
                """).params(utc(start), utc(start.plus(SLOT)), moved).update();

        mockMvc.perform(get(DETAIL + moved).with(signedIn(Role.PATIENT)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.start").value(start.toString()))
                .andExpect(jsonPath("$.end").value(start.plus(SLOT).toString()));
        history(0, 10)
                .andExpect(jsonPath("$.items[0].appointmentId").value(moved.toString()))
                .andExpect(jsonPath("$.items[0].start").value(start.toString()));
    }

    static Stream<Arguments> detailAccess() {
        return Stream.of(
                Arguments.of(Role.PATIENT, OWN, 200),
                Arguments.of(Role.PATIENT, OTHER, 404),
                Arguments.of(Role.PROFESSIONAL, OWN, 200),
                Arguments.of(Role.PROFESSIONAL, OTHER, 404),
                Arguments.of(Role.ADMIN, OWN, 200),
                Arguments.of(Role.ADMIN, OTHER, 200));
    }

    /** The professional is assigned only to the patient's appointments, never to the other patient's. */
    @ParameterizedTest(name = "{0} reads the {1} appointment = {2}")
    @MethodSource("detailAccess")
    void onlyTheOwnerTheAssignedProfessionalAndAnAdminSeeAnAppointment(Role role, String target, int expected)
            throws Exception {
        UUID appointment = OWN.equals(target) ? own.get(3) : otherPatientAppointment;

        ResultActions result =
                mockMvc.perform(get(DETAIL + appointment).with(signedIn(role))).andExpect(status().is(expected));
        if (expected == 404) {
            // The same answer as for an appointment that does not exist, so nothing leaks.
            result.andExpect(jsonPath("$.code").value("NOT_FOUND"));
        }
    }

    @Test
    void theHistoryIsOnlyForPatients() throws Exception {
        mockMvc.perform(get(HISTORY).with(signedIn(Role.PROFESSIONAL))).andExpect(status().isForbidden());
        mockMvc.perform(get(HISTORY).with(signedIn(Role.ADMIN))).andExpect(status().isForbidden());
    }

    @Test
    void theSubjectAloneIsNotEnoughWithoutARole() throws Exception {
        RequestPostProcessor noRole = jwt().jwt(token -> token.subject(PATIENT_SUBJECT));

        mockMvc.perform(get(HISTORY).with(noRole)).andExpect(status().isForbidden());
        mockMvc.perform(get(DETAIL + own.get(3)).with(noRole)).andExpect(status().isForbidden());
    }

    @Test
    void missingOrInvalidTokensAreUnauthorized() throws Exception {
        mockMvc.perform(get(HISTORY)).andExpect(status().isUnauthorized());
        mockMvc.perform(get(DETAIL + own.get(3))).andExpect(status().isUnauthorized());
        mockMvc.perform(get(HISTORY).header(HttpHeaders.AUTHORIZATION, "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized());
    }

    private ResultActions history(int page, int size) throws Exception {
        return mockMvc.perform(get(HISTORY)
                        .param("page", String.valueOf(page))
                        .param("size", String.valueOf(size))
                        .with(signedIn(Role.PATIENT)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(5));
    }

    private String[] ownIds(int... slots) {
        return Arrays.stream(slots).mapToObj(slot -> own.get(slot).toString()).toArray(String[]::new);
    }

    private static RequestPostProcessor signedIn(Role role) {
        return jwt()
                .jwt(token -> token.subject(SUBJECTS.get(role)))
                .authorities(new SimpleGrantedAuthority(role.authority()));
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

    private UUID insertAppointment(UUID patientId, UUID professionalId, int slot, String status) {
        UUID id = UUID.randomUUID();
        Instant start = EIGHT.plus(SLOT.multipliedBy(slot));
        jdbc.sql("""
                INSERT INTO scheduling.appointments
                    (id, patient_id, professional_id, care_unit_id, start_time, end_time, status, billing_mode)
                VALUES (?, ?, ?, ?, ?, ?, ?, 'FREE_STUDENT')
                """).params(id, patientId, professionalId, careUnit, utc(start), utc(start.plus(SLOT)), status)
                .update();
        return id;
    }

    private static Object utc(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
