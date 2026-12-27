package ec.edu.uce.hospitaldia.scheduling.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * DP-134: the database itself rejects invalid or conflicting appointments, even if the application
 * had a bug. Runs the real Flyway migrations on PostgreSQL 15; each test is rolled back.
 */
@JdbcTest(properties = "spring.flyway.enabled=true")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ContextConfiguration(classes = BackendApplication.class)
@ActiveProfiles("test")
@Testcontainers
class AppointmentSchemaTests {

    private static final Instant EIGHT = Instant.parse("2026-12-28T13:00:00Z");
    private static final Instant EIGHT_FIFTEEN = Instant.parse("2026-12-28T13:15:00Z");
    private static final Instant EIGHT_THIRTY = Instant.parse("2026-12-28T13:30:00Z");

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:15-alpine");

    @Autowired
    private JdbcClient jdbc;

    @Test
    void adjacentSlotsOfTheSameProfessionalArePersisted() {
        UUID professional = UUID.randomUUID();

        insert(UUID.randomUUID(), professional, EIGHT, EIGHT_FIFTEEN, "CONFIRMED");
        insert(UUID.randomUUID(), professional, EIGHT_FIFTEEN, EIGHT_THIRTY, "PENDING");

        assertThat(countAppointments()).isEqualTo(2);
    }

    @Test
    void theSameProfessionalCannotHaveTwoActiveAppointmentsAtTheSameStart() {
        UUID professional = UUID.randomUUID();
        insert(UUID.randomUUID(), professional, EIGHT, EIGHT_FIFTEEN, "CONFIRMED");

        assertThatThrownBy(() -> insert(UUID.randomUUID(), professional, EIGHT, EIGHT_FIFTEEN, "PENDING"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void theSamePatientCannotHaveTwoActiveAppointmentsAtTheSameStart() {
        UUID patient = UUID.randomUUID();
        insert(patient, UUID.randomUUID(), EIGHT, EIGHT_FIFTEEN, "CONFIRMED");

        assertThatThrownBy(() -> insert(patient, UUID.randomUUID(), EIGHT, EIGHT_FIFTEEN, "CONFIRMED"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void aCancelledAppointmentStaysInTheHistoryAndFreesTheSlot() {
        UUID professional = UUID.randomUUID();
        insert(UUID.randomUUID(), professional, EIGHT, EIGHT_FIFTEEN, "CANCELLED");

        insert(UUID.randomUUID(), professional, EIGHT, EIGHT_FIFTEEN, "CONFIRMED");

        assertThat(countAppointments()).isEqualTo(2);
    }

    @Test
    void anAppointmentThatDoesNotLastFifteenMinutesIsRejected() {
        assertThatThrownBy(() -> insert(UUID.randomUUID(), UUID.randomUUID(), EIGHT, EIGHT_THIRTY, "CONFIRMED"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void anAppointmentOffTheFifteenMinuteGridIsRejected() {
        Instant eightOhSeven = Instant.parse("2026-12-28T13:07:00Z");

        assertThatThrownBy(() -> insert(UUID.randomUUID(), UUID.randomUUID(), eightOhSeven,
                eightOhSeven.plusSeconds(900), "CONFIRMED"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void anUnknownStatusIsRejected() {
        assertThatThrownBy(() -> insert(UUID.randomUUID(), UUID.randomUUID(), EIGHT, EIGHT_FIFTEEN, "BOOKED"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private void insert(UUID patient, UUID professional, Instant start, Instant end, String status) {
        jdbc.sql("""
                INSERT INTO scheduling.appointments
                    (id, patient_id, professional_id, care_unit_id, start_time, end_time, status, billing_mode)
                VALUES (:id, :patient, :professional, :careUnit, :start, :end, :status, 'FREE_STUDENT')
                """)
                .param("id", UUID.randomUUID())
                .param("patient", patient)
                .param("professional", professional)
                .param("careUnit", UUID.randomUUID())
                .param("start", start.atOffset(ZoneOffset.UTC))
                .param("end", end.atOffset(ZoneOffset.UTC))
                .param("status", status)
                .update();
    }

    private long countAppointments() {
        return jdbc.sql("SELECT count(*) FROM scheduling.appointments").query(Long.class).single();
    }
}