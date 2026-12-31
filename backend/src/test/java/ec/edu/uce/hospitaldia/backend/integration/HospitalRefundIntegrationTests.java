package ec.edu.uce.hospitaldia.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import ec.edu.uce.hospitaldia.payment.application.RefundGateway;
import ec.edu.uce.hospitaldia.payment.application.RefundHospitalCancellations;
import ec.edu.uce.hospitaldia.scheduling.application.CancelAppointmentAsAdmin;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * DP-356: the hospital cancels a confirmed paid appointment through the real Scheduling and Payment
 * adapters on PostgreSQL 15, and the refund is sent after the commit. Stripe is replaced by a mock.
 */
@SpringBootTest(classes = BackendApplication.class, properties = "spring.flyway.enabled=true")
@ActiveProfiles("test")
@DirtiesContext
@Testcontainers
class HospitalRefundIntegrationTests {

    private static final Instant START = Instant.parse("2099-03-02T14:00:00Z");

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:15-alpine");

    @Autowired
    private CancelAppointmentAsAdmin cancelAsAdmin;

    @Autowired
    private RefundHospitalCancellations refunds;

    @Autowired
    private JdbcClient jdbc;

    @MockitoBean
    private RefundGateway gateway;

    @BeforeEach
    void cleanTables() {
        jdbc.sql("TRUNCATE scheduling.appointments, scheduling.appointment_events, payment.payments").update();
    }

    @Test
    void aPaidAppointmentCancelledByTheHospitalIsRefundedOnce() {
        UUID appointment = confirmedAppointment("SANDBOX_PAYMENT_REQUIRED");
        paymentOf(appointment, "SUCCEEDED");
        when(gateway.refund(any())).thenReturn(true);

        cancelAsAdmin.cancel(appointment, UUID.randomUUID(), "La profesional no asistió");
        assertThat(paymentStatus(appointment)).isEqualTo("REFUND_PENDING");

        refunds.refundPending(50);
        refunds.refundPending(50);

        assertThat(paymentStatus(appointment)).isEqualTo("REFUNDED");
        verify(gateway, times(1)).refund(any());
    }

    @Test
    void aFailedRefundKeepsTheCancellationAndIsTriedAgain() {
        UUID appointment = confirmedAppointment("SANDBOX_PAYMENT_REQUIRED");
        paymentOf(appointment, "SUCCEEDED");
        when(gateway.refund(any())).thenReturn(false, true);

        cancelAsAdmin.cancel(appointment, UUID.randomUUID(), "Emergencia");
        refunds.refundPending(50);

        assertThat(paymentStatus(appointment)).isEqualTo("REFUND_PENDING");
        assertThat(jdbc.sql("SELECT status FROM scheduling.appointments").query(String.class).single())
                .isEqualTo("CANCELLED");

        refunds.refundPending(50);

        assertThat(paymentStatus(appointment)).isEqualTo("REFUNDED");
    }

    @Test
    void aFreeStudentAppointmentHasNothingToRefund() {
        UUID appointment = confirmedAppointment("FREE_STUDENT");

        cancelAsAdmin.cancel(appointment, UUID.randomUUID(), "Emergencia");
        refunds.refundPending(50);

        assertThat(jdbc.sql("SELECT count(*) FROM payment.payments").query(Long.class).single()).isZero();
        verify(gateway, times(0)).refund(any());
    }

    private UUID confirmedAppointment(String billingMode) {
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO scheduling.appointments
                    (id, patient_id, professional_id, care_unit_id, start_time, end_time, status, billing_mode)
                VALUES (:id, :patientId, :professionalId, :careUnitId, :start, :end, 'CONFIRMED', :billingMode)
                """)
                .param("id", id)
                .param("patientId", UUID.randomUUID())
                .param("professionalId", UUID.randomUUID())
                .param("careUnitId", UUID.randomUUID())
                .param("start", START.atOffset(ZoneOffset.UTC))
                .param("end", START.plus(Duration.ofMinutes(15)).atOffset(ZoneOffset.UTC))
                .param("billingMode", billingMode)
                .update();
        return id;
    }

    private void paymentOf(UUID appointment, String status) {
        jdbc.sql("""
                INSERT INTO payment.payments
                    (id, appointment_id, checkout_session_id, amount_minor, currency, status, expires_at)
                VALUES (:id, :appointmentId, :sessionId, 1500, 'USD', :status, :expiresAt)
                """)
                .param("id", UUID.randomUUID())
                .param("appointmentId", appointment)
                .param("sessionId", "cs_test_" + appointment)
                .param("status", status)
                .param("expiresAt", START.atOffset(ZoneOffset.UTC))
                .update();
    }

    private String paymentStatus(UUID appointment) {
        return jdbc.sql("SELECT status FROM payment.payments WHERE appointment_id = :id")
                .param("id", appointment)
                .query(String.class)
                .single();
    }
}
