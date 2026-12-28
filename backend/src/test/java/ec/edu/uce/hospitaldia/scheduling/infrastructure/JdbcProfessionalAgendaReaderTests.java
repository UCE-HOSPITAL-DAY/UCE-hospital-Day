package ec.edu.uce.hospitaldia.scheduling.infrastructure;

import static ec.edu.uce.hospitaldia.scheduling.domain.AppointmentStatus.ATTENDED;
import static ec.edu.uce.hospitaldia.scheduling.domain.AppointmentStatus.CANCELLED;
import static ec.edu.uce.hospitaldia.scheduling.domain.AppointmentStatus.NO_SHOW;
import static ec.edu.uce.hospitaldia.scheduling.domain.AppointmentStatus.PENDING;
import static org.assertj.core.api.Assertions.assertThat;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import ec.edu.uce.hospitaldia.scheduling.application.AppointmentSummary;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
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

/** Integration tests for {@link JdbcProfessionalAgendaReader} against PostgreSQL 15; each test is rolled back. */
@JdbcTest(properties = "spring.flyway.enabled=true")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ContextConfiguration(classes = BackendApplication.class)
@Import(JdbcProfessionalAgendaReader.class)
@ActiveProfiles("test")
@DirtiesContext
@Testcontainers
class JdbcProfessionalAgendaReaderTests {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 28);
    private static final Instant EIGHT = Instant.parse("2026-12-28T13:00:00Z");
    private static final Duration SLOT = Duration.ofMinutes(15);
    private static final UUID PROFESSIONAL = UUID.randomUUID();

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:15-alpine");

    @Autowired
    private JdbcProfessionalAgendaReader agenda;

    @Autowired
    private JdbcClient jdbc;

    @Test
    void returnsOnlyTheAppointmentsOfTheProfessionalOnThatDay() {
        UUID own = insert(PROFESSIONAL, EIGHT, "CONFIRMED");
        insert(UUID.randomUUID(), EIGHT, "CONFIRMED");
        insert(PROFESSIONAL, EIGHT.plus(Duration.ofDays(1)), "CONFIRMED");

        assertThat(agenda.agendaOf(PROFESSIONAL, DAY)).extracting(AppointmentSummary::id).containsExactly(own);
    }

    @Test
    void groupsAppointmentsByTheGuayaquilDay() {
        UUID evening = insert(PROFESSIONAL, Instant.parse("2026-12-29T00:30:00Z"), "CONFIRMED");
        insert(PROFESSIONAL, Instant.parse("2026-12-28T04:45:00Z"), "CONFIRMED");

        assertThat(agenda.agendaOf(PROFESSIONAL, DAY)).extracting(AppointmentSummary::id).containsExactly(evening);
    }

    @Test
    void includesEveryStatusOrderedByStartAndThenIdentifier() {
        // Fixed identifiers: Java and PostgreSQL compare random UUIDs differently.
        UUID lower = UUID.fromString("00000000-0000-0000-0000-000000000001");
        UUID higher = UUID.fromString("00000000-0000-0000-0000-000000000002");
        insert(PROFESSIONAL, EIGHT.plus(SLOT.multipliedBy(2)), "ATTENDED");
        insert(PROFESSIONAL, EIGHT.plus(SLOT), "NO_SHOW");
        insert(higher, PROFESSIONAL, EIGHT, "PENDING");
        insert(lower, PROFESSIONAL, EIGHT, "CANCELLED");

        assertThat(agenda.agendaOf(PROFESSIONAL, DAY))
                .extracting(AppointmentSummary::status)
                .containsExactly(CANCELLED, PENDING, NO_SHOW, ATTENDED);
    }

    private UUID insert(UUID professional, Instant start, String status) {
        return insert(UUID.randomUUID(), professional, start, status);
    }

    private UUID insert(UUID id, UUID professional, Instant start, String status) {
        jdbc.sql("""
                INSERT INTO scheduling.appointments
                    (id, patient_id, professional_id, care_unit_id, start_time, end_time, status, billing_mode)
                VALUES
                    (:id, :patientId, :professionalId, :careUnitId, :start, :end, :status, 'FREE_STUDENT')
                """)
                .param("id", id)
                .param("patientId", UUID.randomUUID())
                .param("professionalId", professional)
                .param("careUnitId", UUID.randomUUID())
                .param("start", start.atOffset(ZoneOffset.UTC))
                .param("end", start.plus(SLOT).atOffset(ZoneOffset.UTC))
                .param("status", status)
                .update();
        return id;
    }
}