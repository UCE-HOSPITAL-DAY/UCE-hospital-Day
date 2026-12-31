package ec.edu.uce.hospitaldia.scheduling.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import ec.edu.uce.hospitaldia.scheduling.application.AdminAppointmentFilter;
import ec.edu.uce.hospitaldia.scheduling.application.StoredAppointment;
import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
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
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** DP-223: the administrator's appointment filters on PostgreSQL 15. Each test is rolled back. */
@JdbcTest(properties = "spring.flyway.enabled=true")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ContextConfiguration(classes = BackendApplication.class)
@Import(JdbcAdminAppointmentsReader.class)
@ActiveProfiles("test")
@Testcontainers
class JdbcAdminAppointmentsReaderTests {

    private static final AdminAppointmentFilter ALL = new AdminAppointmentFilter(null, null, null, null);
    /** Monday 1 March 2027, 09:00 in Guayaquil. */
    private static final Instant MONDAY_NINE = Instant.parse("2027-03-01T14:00:00Z");
    /** Sunday 28 February 2027, 23:30 in Guayaquil, but already 1 March in UTC. */
    private static final Instant SUNDAY_NIGHT = Instant.parse("2027-03-01T04:30:00Z");

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:15-alpine");

    @Autowired
    private JdbcAdminAppointmentsReader reader;

    @Autowired
    private JdbcClient jdbc;

    private final UUID torres = UUID.randomUUID();
    private final UUID salazar = UUID.randomUUID();
    private final UUID general = UUID.randomUUID();
    private final UUID dental = UUID.randomUUID();
    private UUID mondayTorres;
    private UUID mondaySalazarCancelled;
    private UUID tuesdaySalazar;
    private UUID sundayNight;

    @BeforeEach
    void appointmentsOfTwoProfessionals() {
        jdbc.sql("TRUNCATE scheduling.appointments").update();
        mondayTorres = insert(torres, general, MONDAY_NINE, "CONFIRMED", null);
        mondaySalazarCancelled = insert(salazar, dental, MONDAY_NINE, "CANCELLED", "PATIENT_REQUEST");
        tuesdaySalazar = insert(salazar, dental, MONDAY_NINE.plusSeconds(86_400), "PENDING", null);
        sundayNight = insert(torres, general, SUNDAY_NIGHT, "CONFIRMED", null);
    }

    @Test
    void withoutFiltersEveryAppointmentIsListedMostRecentFirst() {
        assertThat(reader.find(ALL, 10, 0)).extracting(row -> row.summary().id())
                .startsWith(tuesdaySalazar)
                .endsWith(sundayNight)
                .hasSize(4);
        assertThat(reader.count(ALL)).isEqualTo(4);
    }

    @Test
    void theDateIsAGuayaquilDay() {
        AdminAppointmentFilter monday = new AdminAppointmentFilter(null, null, LocalDate.of(2027, 3, 1), null);

        assertThat(reader.find(monday, 10, 0)).extracting(row -> row.summary().id())
                .containsExactlyInAnyOrder(mondayTorres, mondaySalazarCancelled);
        assertThat(reader.count(monday)).isEqualTo(2);
    }

    @Test
    void professionalUnitAndStatusFiltersAreCombined() {
        assertThat(ids(new AdminAppointmentFilter(salazar, null, null, null)))
                .containsExactlyInAnyOrder(mondaySalazarCancelled, tuesdaySalazar);
        assertThat(ids(new AdminAppointmentFilter(null, general, null, null)))
                .containsExactlyInAnyOrder(mondayTorres, sundayNight);
        assertThat(ids(new AdminAppointmentFilter(salazar, dental, null, AppointmentStatus.CANCELLED)))
                .containsExactly(mondaySalazarCancelled);
    }

    @Test
    void theRowCarriesThePatientAndTheCancellationReason() {
        AdminAppointmentFilter cancelled = new AdminAppointmentFilter(null, null, null, AppointmentStatus.CANCELLED);

        StoredAppointment row = reader.find(cancelled, 10, 0).get(0);

        assertThat(row.patientId()).isNotNull();
        assertThat(row.summary().cancellationReason()).isEqualTo("PATIENT_REQUEST");
    }

    @Test
    void pagesDoNotRepeatAppointments() {
        List<UUID> secondPage = reader.find(ALL, 2, 2).stream().map(row -> row.summary().id()).toList();

        assertThat(reader.find(ALL, 2, 0)).extracting(row -> row.summary().id())
                .doesNotContainAnyElementsOf(secondPage);
    }

    private List<UUID> ids(AdminAppointmentFilter filter) {
        return reader.find(filter, 10, 0).stream().map(row -> row.summary().id()).toList();
    }

    private UUID insert(UUID professional, UUID careUnit, Instant start, String status, String reason) {
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO scheduling.appointments
                    (id, patient_id, professional_id, care_unit_id, start_time, end_time, status, billing_mode,
                     cancellation_reason)
                VALUES (:id, :patientId, :professionalId, :careUnitId, :start, :end, :status, 'FREE_STUDENT',
                        :reason)
                """)
                .param("id", id)
                .param("patientId", UUID.randomUUID())
                .param("professionalId", professional)
                .param("careUnitId", careUnit)
                .param("start", start.atOffset(ZoneOffset.UTC))
                .param("end", start.plusSeconds(900).atOffset(ZoneOffset.UTC))
                .param("status", status)
                .param("reason", reason)
                .update();
        return id;
    }
}
