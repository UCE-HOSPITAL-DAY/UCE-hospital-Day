package ec.edu.uce.hospitaldia.scheduling.infrastructure;

import static ec.edu.uce.hospitaldia.scheduling.domain.AppointmentStatus.ATTENDED;
import static ec.edu.uce.hospitaldia.scheduling.domain.AppointmentStatus.CANCELLED;
import static ec.edu.uce.hospitaldia.scheduling.domain.AppointmentStatus.NO_SHOW;
import static ec.edu.uce.hospitaldia.scheduling.domain.AppointmentStatus.PENDING;
import static org.assertj.core.api.Assertions.assertThat;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import ec.edu.uce.hospitaldia.scheduling.application.AppointmentHistoryPage;
import ec.edu.uce.hospitaldia.scheduling.application.AppointmentSummary;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Integration tests for {@link JdbcPersonalAppointmentsReader} against PostgreSQL 15; each test is rolled back. */
@JdbcTest(properties = "spring.flyway.enabled=true")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ContextConfiguration(classes = BackendApplication.class)
@Import(JdbcPersonalAppointmentsReader.class)
@ActiveProfiles("test")
@DirtiesContext
@Testcontainers
class JdbcPersonalAppointmentsReaderTests {

    private static final Instant EIGHT = Instant.parse("2026-12-28T13:00:00Z");
    private static final Duration SLOT = Duration.ofMinutes(15);
    private static final UUID PATIENT = UUID.randomUUID();
    private static final UUID OTHER_PATIENT = UUID.randomUUID();

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:15-alpine");

    @Autowired
    private JdbcPersonalAppointmentsReader history;

    @Autowired
    private JdbcClient jdbc;

    @Test
    void returnsOnlyTheAppointmentsOfTheOwner() {
        UUID own = insert(PATIENT, at(0), "CONFIRMED");
        insert(OTHER_PATIENT, at(1), "CONFIRMED");

        AppointmentHistoryPage page = history.historyOf(PATIENT, 0, 10);

        assertThat(page.items()).extracting(AppointmentSummary::id).containsExactly(own);
        assertThat(page.totalItems()).isEqualTo(1);
    }

    @Test
    void includesActiveAndPastAppointmentsTheMostRecentFirst() {
        insert(PATIENT, at(0), "ATTENDED");
        insert(PATIENT, at(1), "NO_SHOW");
        insert(PATIENT, at(2), "CANCELLED");
        insert(PATIENT, at(3), "PENDING");

        assertThat(history.historyOf(PATIENT, 0, 10).items())
                .extracting(AppointmentSummary::status)
                .containsExactly(PENDING, CANCELLED, NO_SHOW, ATTENDED);
    }

    @Test
    void ordersAppointmentsWithTheSameStartByIdentifier() {
        // Fixed identifiers: Java and PostgreSQL compare random UUIDs differently.
        UUID lower = UUID.fromString("00000000-0000-0000-0000-000000000001");
        UUID higher = UUID.fromString("00000000-0000-0000-0000-000000000002");
        insert(lower, PATIENT, at(0), "CANCELLED");
        insert(higher, PATIENT, at(0), "PENDING");

        assertThat(history.historyOf(PATIENT, 0, 10).items())
                .extracting(AppointmentSummary::id)
                .containsExactly(higher, lower);
    }

    @Test
    void splitsTheHistoryIntoPagesWithoutLeakingOtherPatients() {
        for (int i = 0; i < 5; i++) {
            insert(PATIENT, at(i), "ATTENDED");
        }
        insert(OTHER_PATIENT, at(9), "CONFIRMED");

        AppointmentHistoryPage first = history.historyOf(PATIENT, 0, 2);
        AppointmentHistoryPage last = history.historyOf(PATIENT, 2, 2);

        assertThat(first.items()).extracting(AppointmentSummary::start).containsExactly(at(4), at(3));
        assertThat(last.items()).extracting(AppointmentSummary::start).containsExactly(at(0));
        assertThat(first.totalItems()).isEqualTo(5);
        assertThat(last.page()).isEqualTo(2);
    }

    @Test
    void reflectsThePersistedRescheduledTime() {
        UUID id = insert(PATIENT, at(0), "CONFIRMED");
        jdbc.sql("UPDATE scheduling.appointments SET start_time = :start, end_time = :end WHERE id = :id")
                .param("start", at(4).atOffset(ZoneOffset.UTC))
                .param("end", at(4).plus(SLOT).atOffset(ZoneOffset.UTC))
                .param("id", id)
                .update();

        assertThat(history.historyOf(PATIENT, 0, 10).items()).singleElement().satisfies(appointment -> {
            assertThat(appointment.start()).isEqualTo(at(4));
            assertThat(appointment.end()).isEqualTo(at(4).plus(SLOT));
        });
    }
    
    @Test
    void findsOneAppointmentWithItsOwner() {
        UUID id = insert(PATIENT, at(0), "CANCELLED");

        assertThat(history.findById(id)).hasValueSatisfying(stored -> {
            assertThat(stored.patientId()).isEqualTo(PATIENT);
            assertThat(stored.summary().id()).isEqualTo(id);
            assertThat(stored.summary().status()).isEqualTo(CANCELLED);
        });
    }

    @Test
    void findsNothingForAnUnknownIdentifier() {
        assertThat(history.findById(UUID.randomUUID())).isEmpty();
    }

    private static Instant at(int slot) {
        return EIGHT.plus(SLOT.multipliedBy(slot));
    }

    private UUID insert(UUID patient, Instant start, String status) {
        return insert(UUID.randomUUID(), patient, start, status);
    }

    private UUID insert(UUID id, UUID patient, Instant start, String status) {
        jdbc.sql("""
                INSERT INTO scheduling.appointments
                    (id, patient_id, professional_id, care_unit_id, start_time, end_time, status, billing_mode)
                VALUES
                    (:id, :patientId, :professionalId, :careUnitId, :start, :end, :status, 'FREE_STUDENT')
                """)
                .param("id", id)
                .param("patientId", patient)
                .param("professionalId", UUID.randomUUID())
                .param("careUnitId", UUID.randomUUID())
                .param("start", start.atOffset(ZoneOffset.UTC))
                .param("end", start.plus(SLOT).atOffset(ZoneOffset.UTC))
                .param("status", status)
                .update();
        return id;
    }
}