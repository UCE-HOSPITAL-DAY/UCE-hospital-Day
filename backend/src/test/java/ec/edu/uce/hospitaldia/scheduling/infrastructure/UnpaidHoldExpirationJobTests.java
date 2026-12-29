package ec.edu.uce.hospitaldia.scheduling.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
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
 * DP-237: runs the hold expiration job by hand (its schedule is off in the test profile) with the real
 * Scheduling and Payment adapters on PostgreSQL 15 and a fixed clock.
 */
@SpringBootTest(classes = BackendApplication.class, properties = "spring.flyway.enabled=true")
@ActiveProfiles("test")
@Import(UnpaidHoldExpirationJobTests.FixedClock.class)
@DirtiesContext
@Testcontainers
class UnpaidHoldExpirationJobTests {

    private static final Instant NOW = Instant.parse("2027-03-01T12:00:00Z");
    private static final Instant START = Instant.parse("2027-03-01T14:00:00Z");

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:15-alpine");

    @Autowired
    private UnpaidHoldExpirationJob job;

    @Autowired
    private JdbcClient jdbc;

    private final UUID professional = UUID.randomUUID();

    @BeforeEach
    void clearTables() {
        jdbc.sql("TRUNCATE scheduling.appointments, payment.payments").update();
    }

    @Test
    void aHoldThatEndedNowCancelsTheAppointmentExpiresThePaymentAndFreesTheSlot() {
        UUID expired = insertPaid(START, "PENDING", "PENDING", NOW);

        job.run();

        assertThat(state(expired)).isEqualTo("CANCELLED PAYMENT_EXPIRED / EXPIRED");
        // The slot is free again: another patient can take it.
        assertThatCode(() -> insertPaid(START, "PENDING", "PENDING", NOW.plusSeconds(1800)))
                .doesNotThrowAnyException();
    }

    @Test
    void aHoldThatHasNotEndedAndAPaidAppointmentAreLeftAsTheyAre() {
        UUID stillHeld = insertPaid(START, "PENDING", "PENDING", NOW.plusSeconds(1));
        UUID paid = insertPaid(START.plusSeconds(900), "CONFIRMED", "SUCCEEDED", NOW.minusSeconds(600));

        job.run();

        assertThat(state(stillHeld)).isEqualTo("PENDING null / PENDING");
        assertThat(state(paid)).isEqualTo("CONFIRMED null / SUCCEEDED");
    }

    @Test
    void runningTheJobAgainChangesNothingMore() {
        UUID expired = insertPaid(START, "PENDING", "PENDING", NOW.minusSeconds(60));

        job.run();
        job.run();

        assertThat(state(expired)).isEqualTo("CANCELLED PAYMENT_EXPIRED / EXPIRED");
    }

    private String state(UUID appointmentId) {
        return jdbc.sql("""
                SELECT a.status, a.cancellation_reason, p.status AS payment_status
                FROM scheduling.appointments a JOIN payment.payments p ON p.appointment_id = a.id
                WHERE a.id = :id
                """)
                .param("id", appointmentId)
                .query((rs, rowNum) -> rs.getString("status") + " " + rs.getString("cancellation_reason")
                        + " / " + rs.getString("payment_status"))
                .single();
    }

    private UUID insertPaid(Instant start, String status, String paymentStatus, Instant holdExpiresAt) {
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO scheduling.appointments
                    (id, patient_id, professional_id, care_unit_id, start_time, end_time, status, billing_mode)
                VALUES (:id, :patientId, :professionalId, :careUnitId, :start, :end, :status,
                        'SANDBOX_PAYMENT_REQUIRED')
                """)
                .param("id", id)
                .param("patientId", UUID.randomUUID())
                .param("professionalId", professional)
                .param("careUnitId", UUID.randomUUID())
                .param("start", start.atOffset(ZoneOffset.UTC))
                .param("end", start.plusSeconds(900).atOffset(ZoneOffset.UTC))
                .param("status", status)
                .update();
        jdbc.sql("""
                INSERT INTO payment.payments (id, appointment_id, amount_minor, currency, status, expires_at)
                VALUES (:id, :appointmentId, 1500, 'USD', :status, :expiresAt)
                """)
                .param("id", UUID.randomUUID())
                .param("appointmentId", id)
                .param("status", paymentStatus)
                .param("expiresAt", holdExpiresAt.atOffset(ZoneOffset.UTC))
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
