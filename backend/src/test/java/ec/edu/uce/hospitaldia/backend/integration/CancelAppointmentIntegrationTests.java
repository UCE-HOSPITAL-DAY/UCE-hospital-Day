package ec.edu.uce.hospitaldia.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import ec.edu.uce.hospitaldia.scheduling.application.AppointmentEvents;
import ec.edu.uce.hospitaldia.scheduling.application.CancelAppointment;
import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentCancelled;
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
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * DP-152: cancels through the real Scheduling and Payment adapters on PostgreSQL 15. The tests are
 * not transactional, so the commit and the rollback are those of the use case.
 */
@SpringBootTest(classes = BackendApplication.class, properties = "spring.flyway.enabled=true")
@ActiveProfiles("test")
@Import(CancelAppointmentIntegrationTests.FixedClock.class)
@DirtiesContext
@Testcontainers
class CancelAppointmentIntegrationTests {

    private static final Instant NOW = Instant.parse("2027-03-01T12:00:00Z");
    private static final Instant START = Instant.parse("2027-03-01T14:00:00Z");

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:15-alpine");

    @Autowired
    private CancelAppointment cancelAppointment;

    @Autowired
    private JdbcClient jdbc;

    @MockitoSpyBean
    private AppointmentEvents events;

    private final UUID patient = UUID.randomUUID();
    private UUID appointment;

    @BeforeEach
    void aPendingPaidAppointment() {
        jdbc.sql("TRUNCATE scheduling.appointments, scheduling.appointment_events, payment.payments").update();
        appointment = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO scheduling.appointments
                    (id, patient_id, professional_id, care_unit_id, start_time, end_time, status, billing_mode)
                VALUES (:id, :patientId, :professionalId, :careUnitId, :start, :end, 'PENDING',
                        'SANDBOX_PAYMENT_REQUIRED')
                """)
                .param("id", appointment)
                .param("patientId", patient)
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
                .param("expiresAt", NOW.plus(Duration.ofMinutes(30)).atOffset(ZoneOffset.UTC))
                .update();
    }

    @Test
    void theCancellationThePaymentAndTheEventAreCommittedTogether() {
        cancelAppointment.cancel(appointment, patient);

        assertThat(appointmentState()).isEqualTo("CANCELLED PATIENT_REQUEST");
        assertThat(paymentStatus()).isEqualTo("EXPIRED");
        assertThat(jdbc.sql("SELECT * FROM scheduling.appointment_events").query((rs, rowNum) -> {
            assertThat(rs.getObject("appointment_id", UUID.class)).isEqualTo(appointment);
            assertThat(rs.getString("event_type")).isEqualTo("APPOINTMENT_CANCELLED");
            assertThat(rs.getObject("actor_id", UUID.class)).isEqualTo(patient);
            assertThat(rs.getString("reason")).isEqualTo("PATIENT_REQUEST");
            assertThat(rs.getObject("occurred_at", OffsetDateTime.class).toInstant()).isEqualTo(NOW);
            assertThat(rs.getObject("processed_at")).isNull();
            return rowNum;
        }).list()).hasSize(1);
    }

    @Test
    void aFailureRollsBackTheCancellationAndLeavesNoEvent() {
        doThrow(new IllegalStateException("event store down")).when(events).record(any(AppointmentCancelled.class));

        assertThatThrownBy(() -> cancelAppointment.cancel(appointment, patient))
                .isInstanceOf(IllegalStateException.class);

        assertThat(appointmentState()).isEqualTo("PENDING null");
        assertThat(paymentStatus()).isEqualTo("PENDING");
        assertThat(jdbc.sql("SELECT count(*) FROM scheduling.appointment_events").query(Long.class).single())
                .isZero();
    }

    private String appointmentState() {
        return jdbc.sql("SELECT status, cancellation_reason FROM scheduling.appointments WHERE id = :id")
                .param("id", appointment)
                .query((rs, rowNum) -> rs.getString("status") + " " + rs.getString("cancellation_reason"))
                .single();
    }

    private String paymentStatus() {
        return jdbc.sql("SELECT status FROM payment.payments WHERE appointment_id = :id")
                .param("id", appointment)
                .query(String.class)
                .single();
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
