package ec.edu.uce.hospitaldia.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import ec.edu.uce.hospitaldia.scheduling.application.BookingPersistence;
import ec.edu.uce.hospitaldia.scheduling.application.PaidHoldExpiration;
import ec.edu.uce.hospitaldia.scheduling.domain.Appointment;
import ec.edu.uce.hospitaldia.scheduling.domain.TimeSlot;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * DP-141: runs {@link BookingPersistence} with the real Scheduling and Payment adapters on PostgreSQL
 * 15. The tests are not transactional, so the commit and the rollback are those of the service. The
 * context is closed after the class, while its database container is still running.
 */
@SpringBootTest(classes = BackendApplication.class, properties = "spring.flyway.enabled=true")
@ActiveProfiles("test")
@DirtiesContext
@Testcontainers
class BookingPersistenceTests {

    private static final Instant START = Instant.parse("2026-12-28T13:00:00Z");
    private static final Instant HOLD_EXPIRES_AT = Instant.parse("2026-12-27T20:30:00Z");

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:15-alpine");

    @Autowired
    private BookingPersistence bookingPersistence;

    @Autowired
    private PaidHoldExpiration paidHoldExpiration;

    @Autowired
    private JdbcClient jdbc;

    @BeforeEach
    void clearTables() {
        jdbc.sql("TRUNCATE scheduling.appointments, payment.payments").update();
    }

    @Test
    void aFreeAppointmentIsSavedWithoutAPayment() {
        Appointment appointment = Appointment.bookFree(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), TimeSlot.startingAt(START));

        bookingPersistence.save(appointment);

        assertSaved(appointment, "CONFIRMED", "FREE_STUDENT");
        assertThat(count("payment.payments")).isZero();
    }

    @Test
    void aPaidAppointmentIsSavedWithAPendingPaymentThatKeepsThePriceAndTheHold() {
        Appointment appointment = paidAppointment(1500);

        bookingPersistence.save(appointment);

        assertSaved(appointment, "PENDING", "SANDBOX_PAYMENT_REQUIRED");
        assertThat(jdbc.sql("SELECT * FROM payment.payments").query((rs, rowNum) -> {
            assertThat(rs.getObject("id", UUID.class)).isNotNull();
            assertThat(rs.getObject("appointment_id", UUID.class)).isEqualTo(appointment.id());
            assertThat(rs.getString("checkout_session_id")).isNull();
            assertThat(rs.getLong("amount_minor")).isEqualTo(1500);
            assertThat(rs.getString("currency")).isEqualTo("USD");
            assertThat(rs.getString("status")).isEqualTo("PENDING");
            assertThat(rs.getObject("expires_at", OffsetDateTime.class).toInstant()).isEqualTo(HOLD_EXPIRES_AT);
            assertThat(rs.getObject("created_at", OffsetDateTime.class)).isNotNull();
            return rowNum;
        }).list()).hasSize(1);
    }

    @Test
    void whenThePaymentCannotBeSavedTheAppointmentIsNotSavedEither() {
        // A temporary constraint makes PostgreSQL itself reject the payment insert.
        jdbc.sql("ALTER TABLE payment.payments ADD CONSTRAINT ck_test_reject CHECK (amount_minor <> 999)").update();
        try {
            assertThatThrownBy(() -> bookingPersistence.save(paidAppointment(999)))
                    .isInstanceOf(DataIntegrityViolationException.class)
                    .hasMessageContaining("ck_test_reject");
        } finally {
            jdbc.sql("ALTER TABLE payment.payments DROP CONSTRAINT ck_test_reject").update();
        }

        assertThat(count("scheduling.appointments")).isZero();
        assertThat(count("payment.payments")).isZero();
    }

    @Test
    void theHoldLastsThirtyMinutesByDefault() {
        Instant before = Instant.now();

        assertThat(paidHoldExpiration.expiresAt())
                .isBetween(before.plus(Duration.ofMinutes(30)), Instant.now().plus(Duration.ofMinutes(30)));
    }

    private static Appointment paidAppointment(long amountMinor) {
        return Appointment.bookPaid(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                TimeSlot.startingAt(START), amountMinor, "USD", HOLD_EXPIRES_AT);
    }

    private void assertSaved(Appointment appointment, String status, String billingMode) {
        assertThat(jdbc.sql("SELECT * FROM scheduling.appointments").query((rs, rowNum) -> {
            assertThat(rs.getObject("id", UUID.class)).isEqualTo(appointment.id());
            assertThat(rs.getObject("patient_id", UUID.class)).isEqualTo(appointment.patientId());
            assertThat(rs.getObject("professional_id", UUID.class)).isEqualTo(appointment.professionalId());
            assertThat(rs.getObject("care_unit_id", UUID.class)).isEqualTo(appointment.careUnitId());
            assertThat(rs.getObject("start_time", OffsetDateTime.class).toInstant()).isEqualTo(START);
            assertThat(rs.getObject("end_time", OffsetDateTime.class).toInstant())
                    .isEqualTo(START.plus(TimeSlot.DURATION));
            assertThat(rs.getString("status")).isEqualTo(status);
            assertThat(rs.getString("billing_mode")).isEqualTo(billingMode);
            assertThat(rs.getLong("schedule_revision")).isZero();
            return rowNum;
        }).list()).hasSize(1);
    }

    private long count(String table) {
        return jdbc.sql("SELECT count(*) FROM " + table).query(Long.class).single();
    }
}
