package ec.edu.uce.hospitaldia.scheduling.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import ec.edu.uce.hospitaldia.scheduling.application.AppointmentRepository;
import ec.edu.uce.hospitaldia.scheduling.application.SlotUnavailableException;
import ec.edu.uce.hospitaldia.scheduling.domain.TimeSlot;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * DP-157: moves an appointment in place on PostgreSQL 15. Each test runs the reschedule in its own
 * transaction, as the use case will, so a rejected move really rolls back.
 */
@JdbcTest(properties = "spring.flyway.enabled=true")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ContextConfiguration(classes = BackendApplication.class)
@Import(JdbcAppointmentRepository.class)
@ActiveProfiles("test")
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Testcontainers
class JdbcAppointmentRepositoryTests {

    private static final Instant ORIGINAL = Instant.parse("2027-03-01T14:00:00Z");
    private static final Instant NEW_START = Instant.parse("2027-03-02T09:00:00Z");
    private static final UUID PATIENT = UUID.randomUUID();
    private static final UUID PROFESSIONAL = UUID.randomUUID();
    private static final UUID UNIT = UUID.randomUUID();

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:15-alpine");

    @Autowired
    private AppointmentRepository appointments;

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private UUID appointment;

    @BeforeEach
    void aConfirmedAppointment() {
        jdbc.sql("TRUNCATE scheduling.appointments").update();
        appointment = insert(PATIENT, PROFESSIONAL, ORIGINAL, "CONFIRMED");
    }

    @Test
    void theSameAppointmentMovesAndItsRevisionGoesUp() {
        long revision = inTransaction(() -> appointments.reschedule(appointment, TimeSlot.startingAt(NEW_START)));

        assertThat(revision).isEqualTo(1);
        assertThat(row(appointment)).isEqualTo(
                PATIENT + " " + PROFESSIONAL + " " + UNIT + " " + NEW_START + " " + NEW_START.plusSeconds(900)
                        + " CONFIRMED FREE_STUDENT 1");
        assertThat(jdbc.sql("SELECT count(*) FROM scheduling.appointments").query(Long.class).single())
                .isEqualTo(1);
    }

    @Test
    void aNewTimeTakenByTheProfessionalKeepsTheOriginalReservation() {
        insert(UUID.randomUUID(), PROFESSIONAL, NEW_START, "CONFIRMED");

        assertThatThrownBy(() -> inTransaction(
                () -> appointments.reschedule(appointment, TimeSlot.startingAt(NEW_START))))
                .isInstanceOf(SlotUnavailableException.class)
                .hasMessage("The slot is no longer available");

        assertOriginalKept();
    }

    @Test
    void aNewTimeWhenThePatientIsBusyKeepsTheOriginalReservation() {
        insert(PATIENT, UUID.randomUUID(), NEW_START, "PENDING");

        assertThatThrownBy(() -> inTransaction(
                () -> appointments.reschedule(appointment, TimeSlot.startingAt(NEW_START))))
                .isInstanceOf(SlotUnavailableException.class)
                .hasMessageContaining("patient already has");

        assertOriginalKept();
    }

    @Test
    void aCancelledAppointmentAtTheNewTimeDoesNotBlockIt() {
        insert(UUID.randomUUID(), PROFESSIONAL, NEW_START, "CANCELLED");

        assertThat(inTransaction(() -> appointments.reschedule(appointment, TimeSlot.startingAt(NEW_START))))
                .isEqualTo(1);
    }

    @Test
    void onlyAConfirmedAppointmentMoves() {
        jdbc.sql("UPDATE scheduling.appointments SET status = 'CANCELLED' WHERE id = :id")
                .param("id", appointment).update();

        assertThatThrownBy(() -> inTransaction(
                () -> appointments.reschedule(appointment, TimeSlot.startingAt(NEW_START))))
                .isInstanceOf(IllegalStateException.class);

        assertThat(row(appointment)).contains(ORIGINAL.toString()).endsWith("CANCELLED FREE_STUDENT 0");
    }

    private void assertOriginalKept() {
        assertThat(row(appointment)).isEqualTo(
                PATIENT + " " + PROFESSIONAL + " " + UNIT + " " + ORIGINAL + " " + ORIGINAL.plusSeconds(900)
                        + " CONFIRMED FREE_STUDENT 0");
    }

    private long inTransaction(Supplier<Long> work) {
        return new TransactionTemplate(transactionManager).execute(status -> work.get());
    }

    private String row(UUID id) {
        return jdbc.sql("SELECT * FROM scheduling.appointments WHERE id = :id")
                .param("id", id)
                .query((rs, rowNum) -> rs.getObject("patient_id", UUID.class)
                        + " " + rs.getObject("professional_id", UUID.class)
                        + " " + rs.getObject("care_unit_id", UUID.class)
                        + " " + rs.getObject("start_time", OffsetDateTime.class).toInstant()
                        + " " + rs.getObject("end_time", OffsetDateTime.class).toInstant()
                        + " " + rs.getString("status")
                        + " " + rs.getString("billing_mode")
                        + " " + rs.getLong("schedule_revision"))
                .single();
    }

    private UUID insert(UUID patient, UUID professional, Instant start, String status) {
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO scheduling.appointments
                    (id, patient_id, professional_id, care_unit_id, start_time, end_time, status, billing_mode)
                VALUES (:id, :patient, :professional, :unit, :start, :end, :status, 'FREE_STUDENT')
                """)
                .param("id", id)
                .param("patient", patient)
                .param("professional", professional)
                .param("unit", UNIT)
                .param("start", start.atOffset(ZoneOffset.UTC))
                .param("end", start.plusSeconds(900).atOffset(ZoneOffset.UTC))
                .param("status", status)
                .update();
        return id;
    }
}
