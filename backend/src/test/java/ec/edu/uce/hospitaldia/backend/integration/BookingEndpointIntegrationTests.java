package ec.edu.uce.hospitaldia.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import ec.edu.uce.hospitaldia.shared.security.Role;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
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
 * DP-143: books through the HTTP endpoint with every real adapter on PostgreSQL 15. Only the clock
 * is fixed.
 */
@SpringBootTest(classes = BackendApplication.class, properties = "spring.flyway.enabled=true")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(BookingEndpointIntegrationTests.FixedClock.class)
@DirtiesContext
@Testcontainers
class BookingEndpointIntegrationTests {

    /** Monday 07:00 in Guayaquil. */
    private static final Instant NOW = Instant.parse("2027-03-01T12:00:00Z");
    private static final String SUBJECT = "kc-booking-subject-1";
    private static final String STUDENT = "sofia.student@uce-demo.test";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:15-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcClient jdbc;

    private final UUID careUnit = UUID.randomUUID();
    private final UUID professional = UUID.randomUUID();

    @BeforeEach
    void setUpCatalogAndRoster() {
        jdbc.sql("""
                TRUNCATE scheduling.appointments, payment.payments, identity.users, identity.student_roster,
                    catalog.working_schedules, catalog.professionals, catalog.care_units
                """).update();
        jdbc.sql("INSERT INTO identity.student_roster (email, active) VALUES (?, TRUE)").param(STUDENT).update();
        jdbc.sql("INSERT INTO catalog.care_units (id, name, type) VALUES (?, 'Medicina General', 'CONSULTATION')")
                .param(careUnit).update();
        jdbc.sql("""
                INSERT INTO catalog.professionals (id, user_id, care_unit_id, display_name)
                VALUES (?, ?, ?, 'Dra. Ana Torres')
                """).params(professional, UUID.randomUUID(), careUnit).update();
        jdbc.sql("""
                INSERT INTO catalog.working_schedules (id, professional_id, day_of_week, start_time, end_time, active)
                VALUES (?, ?, 1, '08:00', '12:00', TRUE)
                """).params(UUID.randomUUID(), professional).update();
    }

    @Test
    void aSignedInStudentBooksAndTheAppointmentIsSavedForTheirProfile() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me").with(student())).andExpect(status().isOk());

        // 09:00 in Guayaquil, sent with its offset and answered in UTC.
        book("2027-03-01T09:00:00-05:00")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.start").value("2027-03-01T14:00:00Z"))
                .andExpect(jsonPath("$.billingMode").value("FREE_STUDENT"))
                .andExpect(jsonPath("$.amountMinor").doesNotExist())
                .andExpect(jsonPath("$.holdExpiresAt").doesNotExist());

        assertThat(jdbc.sql("""
                SELECT count(*) FROM scheduling.appointments a JOIN identity.users u ON u.id = a.patient_id
                WHERE u.keycloak_subject = ? AND a.professional_id = ? AND a.care_unit_id = ?
                  AND a.status = 'CONFIRMED' AND a.billing_mode = 'FREE_STUDENT'
                """).params(SUBJECT, professional, careUnit).query(Long.class).single()).isEqualTo(1);
    }

    @Test
    void rejectedBookingsAreNotSaved() throws Exception {
        book("2027-03-01T14:00:00Z")
                .andExpect(status().is(422)).andExpect(jsonPath("$.code").value("PATIENT_PROFILE_REQUIRED"));

        mockMvc.perform(get("/api/v1/auth/me").with(student())).andExpect(status().isOk());
        book("2027-03-01T14:07:00Z")
                .andExpect(status().is(422)).andExpect(jsonPath("$.code").value("SLOT_OFF_GRID"));
        book("2027-03-02T14:00:00Z")
                .andExpect(status().is(422)).andExpect(jsonPath("$.code").value("SLOT_OUTSIDE_BOOKING_WINDOW"));
        // Inside the window, but after the professional's working hours.
        book("2027-03-01T18:00:00Z")
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("SLOT_UNAVAILABLE"));

        assertThat(jdbc.sql("SELECT count(*) FROM scheduling.appointments").query(Long.class).single()).isZero();
    }

    private ResultActions book(String slotStart) throws Exception {
        return mockMvc.perform(post("/api/v1/appointments")
                .with(student())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"professionalId": "%s", "careUnitId": "%s", "slotStart": "%s"}
                        """.formatted(professional, careUnit, slotStart)));
    }

    private static RequestPostProcessor student() {
        return jwt()
                .jwt(token -> token.subject(SUBJECT).claim("email", STUDENT).claim("email_verified", true))
                .authorities(new SimpleGrantedAuthority(Role.PATIENT.authority()));
    }

    @TestConfiguration
    static class FixedClock {

        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(NOW, ZoneOffset.UTC);
        }
    }
}
