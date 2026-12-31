package ec.edu.uce.hospitaldia.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import ec.edu.uce.hospitaldia.scheduling.application.CancelAppointmentAsAdmin;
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
 * DP-224: the hospital cancels a pending paid appointment ten minutes after its start, through the
 * real Scheduling and Payment adapters on PostgreSQL 15, and the audit record keeps its note.
 */
@SpringBootTest(classes = BackendApplication.class, properties = "spring.flyway.enabled=true")
@ActiveProfiles("test")
@Import(AdminCancellationIntegrationTests.FixedClock.class)
@DirtiesContext
@Testcontainers
class AdminCancellationIntegrationTests {

    private static final Instant START = Instant.parse("2027-03-01T14:00:00Z");
    private static final Instant NOW = START.plus(Duration.ofMinutes(10));

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:15-alpine");

    @Autowired
    private CancelAppointmentAsAdmin cancelAsAdmin;

    @Autowired
    private JdbcClient jdbc;

    private final UUID admin = UUID.randomUUID();
    private UUID appointment;

    @BeforeEach
    void aPendingPaidAppointmentThatHasStarted() {
        jdbc.sql("TRUNCATE scheduling.appointments, scheduling.appointment_events, payment.payments").update();
        appointment = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO scheduling.appointments
                    (id, patient_id, professional_id, care_unit_id, start_time, end_time, status, billing_mode)
                VALUES (:id, :patientId, :professionalId, :careUnitId, :start, :end, 'PENDING',
                        'SANDBOX_PAYMENT_REQUIRED')
                """)
                .param("id", appointment)
                .param("patientId", UUID.randomUUID())
                .param("professionalId", UUID.randomUUID())
                .param("careUnitId", UUID.randomUUID())
                .param("start", START.atOffset(ZoneOffset.UTC))
                .param("end", START.plus(Duration.ofMinutes(15)).atOffset(ZoneOffset.UTC))
                .update();
        jdbc.sql("""
                INSERT INTO payment.payments (id, appointment_id, amount_minor, currency, status, expires_at)
                VALUES (:id, :appointmentId, 1500, 'USD', 'PENDING', :expiresAt)
                """)
                .param("id", UUID.randomUUID())
                .param("appointmentId", appointment)
                .param("expiresAt", NOW.plus(Duration.ofMinutes(20)).atOffset(ZoneOffset.UTC))
                .update();
    }

    @Test
    void theCancellationThePaymentAndTheAuditRecordAreCommittedTogether() {
        cancelAsAdmin.cancel(appointment, admin, "La profesional no asistió");

        assertThat(jdbc.sql("SELECT status || ' ' || cancellation_reason FROM scheduling.appointments")
                .query(String.class).single())
                .isEqualTo("CANCELLED ADMIN_CANCELLED");
        assertThat(jdbc.sql("SELECT status FROM payment.payments WHERE appointment_id = :id")
                .param("id", appointment).query(String.class).single())
                .isEqualTo("EXPIRED");
        assertThat(jdbc.sql("SELECT * FROM scheduling.appointment_events").query((rs, rowNum) -> {
            assertThat(rs.getString("event_type")).isEqualTo("APPOINTMENT_CANCELLED");
            assertThat(rs.getObject("actor_id", UUID.class)).isEqualTo(admin);
            assertThat(rs.getString("reason")).isEqualTo("ADMIN_CANCELLED");
            assertThat(rs.getString("note")).isEqualTo("La profesional no asistió");
            assertThat(rs.getObject("schedule_revision")).isNull();
            assertThat(rs.getObject("occurred_at", OffsetDateTime.class).toInstant()).isEqualTo(NOW);
            return rowNum;
        }).list()).hasSize(1);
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
