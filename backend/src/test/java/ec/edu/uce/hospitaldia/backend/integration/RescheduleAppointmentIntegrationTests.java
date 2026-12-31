package ec.edu.uce.hospitaldia.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import ec.edu.uce.hospitaldia.scheduling.application.RescheduleAppointment;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * DP-158: reschedules through the real Scheduling, Catalog and Payment adapters on PostgreSQL 15 and
 * checks the stored AppointmentRescheduled event. The test is not transactional, so the commit is
 * that of the use case.
 */
@SpringBootTest(classes = BackendApplication.class, properties = "spring.flyway.enabled=true")
@ActiveProfiles("test")
@Import(RescheduleAppointmentIntegrationTests.FixedClock.class)
@DirtiesContext
@Testcontainers
class RescheduleAppointmentIntegrationTests {

    /** Monday 07:00 in Guayaquil. */
    private static final Instant NOW = Instant.parse("2027-03-01T12:00:00Z");
    /** Monday 09:00 in Guayaquil. */
    private static final Instant ORIGINAL = Instant.parse("2027-03-01T14:00:00Z");
    /** Monday 10:00 in Guayaquil. */
    private static final Instant NEW_START = Instant.parse("2027-03-01T15:00:00Z");

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:15-alpine");

    @Autowired
    private RescheduleAppointment rescheduleAppointment;

    @Autowired
    private JdbcClient jdbc;

    private final UUID patient = UUID.randomUUID();
    private UUID careUnit;
    private UUID professional;

    @BeforeEach
    void aConfirmedAppointmentWithAProfessionalWhoWorksOnMondays() {
        jdbc.sql("""
                TRUNCATE scheduling.appointments, scheduling.appointment_events, payment.payments,
                    catalog.working_schedules, catalog.professionals, catalog.care_units, catalog.closed_days
                """).update();
        careUnit = UUID.randomUUID();
        jdbc.sql("INSERT INTO catalog.care_units (id, name, type) VALUES (:id, 'Medicina General', 'CONSULTATION')")
                .param("id", careUnit).update();
        professional = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO catalog.professionals (id, user_id, care_unit_id, display_name)
                VALUES (:id, :userId, :careUnitId, 'Dra. Ana Torres')
                """)
                .param("id", professional).param("userId", UUID.randomUUID()).param("careUnitId", careUnit).update();
        jdbc.sql("""
                INSERT INTO catalog.working_schedules (id, professional_id, day_of_week, start_time, end_time, active)
                VALUES (:id, :professionalId, 1, '08:00', '12:00', TRUE)
                """)
                .param("id", UUID.randomUUID()).param("professionalId", professional).update();
    }

    @Test
    void theAppointmentMovesAndItsRescheduledEventIsStored() {
        UUID appointment = insertConfirmedAppointment();

        rescheduleAppointment.reschedule(appointment, patient, NEW_START);

        assertThat(jdbc.sql("SELECT * FROM scheduling.appointments").query((rs, rowNum) -> {
            assertThat(rs.getObject("id", UUID.class)).isEqualTo(appointment);
            assertThat(rs.getObject("start_time", OffsetDateTime.class).toInstant()).isEqualTo(NEW_START);
            assertThat(rs.getString("status")).isEqualTo("CONFIRMED");
            assertThat(rs.getLong("schedule_revision")).isEqualTo(1);
            return rowNum;
        }).list()).hasSize(1);
        assertThat(jdbc.sql("SELECT * FROM scheduling.appointment_events").query((rs, rowNum) -> {
            assertThat(rs.getObject("appointment_id", UUID.class)).isEqualTo(appointment);
            assertThat(rs.getString("event_type")).isEqualTo("APPOINTMENT_RESCHEDULED");
            assertThat(rs.getObject("actor_id", UUID.class)).isEqualTo(patient);
            assertThat(rs.getString("reason")).isNull();
            assertThat(rs.getLong("schedule_revision")).isEqualTo(1);
            assertThat(rs.getObject("occurred_at", OffsetDateTime.class).toInstant()).isEqualTo(NOW);
            assertThat(rs.getObject("processed_at")).isNull();
            return rowNum;
        }).list()).hasSize(1);
    }

    private UUID insertConfirmedAppointment() {
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO scheduling.appointments
                    (id, patient_id, professional_id, care_unit_id, start_time, end_time, status, billing_mode)
                VALUES (:id, :patientId, :professionalId, :careUnitId, :start, :end, 'CONFIRMED', 'FREE_STUDENT')
                """)
                .param("id", id)
                .param("patientId", patient)
                .param("professionalId", professional)
                .param("careUnitId", careUnit)
                .param("start", ORIGINAL.atOffset(ZoneOffset.UTC))
                .param("end", ORIGINAL.plus(Duration.ofMinutes(15)).atOffset(ZoneOffset.UTC))
                .update();
        return id;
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
