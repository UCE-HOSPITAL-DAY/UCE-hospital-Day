package ec.edu.uce.hospitaldia.backend.integration;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import ec.edu.uce.hospitaldia.scheduling.application.BookAppointment;
import ec.edu.uce.hospitaldia.scheduling.application.BookAppointmentCommand;
import ec.edu.uce.hospitaldia.scheduling.application.OccupiedSlotsReader;
import ec.edu.uce.hospitaldia.scheduling.application.PatientEmail;
import ec.edu.uce.hospitaldia.scheduling.application.ServiceTariffQuery;
import ec.edu.uce.hospitaldia.scheduling.application.SlotUnavailableException;
import ec.edu.uce.hospitaldia.scheduling.domain.Appointment;
import ec.edu.uce.hospitaldia.scheduling.domain.PriceSnapshot;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * DP-142: books through the real Scheduling, Catalog, Identity and Payment adapters on PostgreSQL 15.
 * Only the clock and the tariff, which Catalog does not publish yet, are replaced. The tests are not
 * transactional, so the commits and rollbacks are those of the use case.
 */
@SpringBootTest(classes = BackendApplication.class, properties = "spring.flyway.enabled=true")
@ActiveProfiles("test")
@Import(BookAppointmentIntegrationTests.FixedClock.class)
@DirtiesContext
@Testcontainers
class BookAppointmentIntegrationTests {

    /** Monday 07:00 in Guayaquil. */
    private static final Instant NOW = Instant.parse("2027-03-01T12:00:00Z");
    /** Monday 09:00 in Guayaquil. */
    private static final Instant NINE = Instant.parse("2027-03-01T14:00:00Z");
    private static final PatientEmail STUDENT = new PatientEmail("sofia.student@uce-demo.test", true);
    private static final PatientEmail EMPLOYEE = new PatientEmail("mateo.employee@uce-demo.test", true);

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:15-alpine");

    @Autowired
    private BookAppointment bookAppointment;

    @Autowired
    private JdbcClient jdbc;

    @MockitoBean
    private ServiceTariffQuery serviceTariffs;

    @MockitoSpyBean
    private OccupiedSlotsReader occupiedSlots;

    private UUID careUnit;
    private UUID professional;

    @BeforeEach
    void setUpCatalogRosterAndTariff() {
        jdbc.sql("""
                TRUNCATE scheduling.appointments, payment.payments, identity.student_roster,
                    catalog.working_schedules, catalog.professionals, catalog.care_units
                """).update();
        jdbc.sql("INSERT INTO identity.student_roster (email, active) VALUES (?, TRUE)")
                .param(STUDENT.address()).update();
        careUnit = insertCareUnit("Medicina General");
        professional = insertProfessional(careUnit);
        when(serviceTariffs.tariffOf(any())).thenReturn(Optional.of(new PriceSnapshot(1500, "USD")));
    }

    @Test
    void aStudentBookingIsSavedAsConfirmedWithoutAPayment() {
        Appointment appointment = bookAppointment.book(command(UUID.randomUUID(), STUDENT, professional, careUnit));

        assertThat(savedAppointments()).containsExactly(appointment.id() + " CONFIRMED FREE_STUDENT");
        assertThat(count("payment.payments")).isZero();
    }

    @Test
    void aPaidBookingIsSavedAsPendingWithItsPaymentHold() {
        Appointment appointment = bookAppointment.book(command(UUID.randomUUID(), EMPLOYEE, professional, careUnit));

        assertThat(savedAppointments()).containsExactly(appointment.id() + " PENDING SANDBOX_PAYMENT_REQUIRED");
        assertThat(jdbc.sql("SELECT * FROM payment.payments").query((rs, rowNum) -> {
            assertThat(rs.getObject("appointment_id", UUID.class)).isEqualTo(appointment.id());
            assertThat(rs.getLong("amount_minor")).isEqualTo(1500);
            assertThat(rs.getString("currency")).isEqualTo("USD");
            assertThat(rs.getString("status")).isEqualTo("PENDING");
            assertThat(rs.getObject("expires_at", OffsetDateTime.class).toInstant())
                    .isEqualTo(NOW.plus(Duration.ofMinutes(30)));
            return rowNum;
        }).list()).hasSize(1);
    }

    @Test
    void aSlotAlreadyBookedIsNoLongerAvailable() {
        bookAppointment.book(command(UUID.randomUUID(), STUDENT, professional, careUnit));

        assertThatThrownBy(() ->
                bookAppointment.book(command(UUID.randomUUID(), EMPLOYEE, professional, careUnit)))
                .isInstanceOf(SlotUnavailableException.class);

        assertThat(count("scheduling.appointments")).isEqualTo(1);
    }

    @Test
    void ofTwoSimultaneousBookingsOfTheSameSlotOnlyOneIsSaved() throws Exception {
        // Both bookings read the slot as free before either one inserts, so the unique index decides.
        CyclicBarrier bothReadTheSlotAsFree = new CyclicBarrier(2);
        doAnswer(invocation -> {
            Object occupied = invocation.callRealMethod();
            bothReadTheSlotAsFree.await(30, SECONDS);
            return occupied;
        }).when(occupiedSlots).occupiedSlotsOf(any(), any(), any());

        ExecutorService pool = Executors.newFixedThreadPool(2);
        List<Optional<RuntimeException>> results;
        try {
            Future<Optional<RuntimeException>> first = pool.submit(this::tryToBook);
            Future<Optional<RuntimeException>> second = pool.submit(this::tryToBook);
            results = List.of(first.get(60, SECONDS), second.get(60, SECONDS));
        } finally {
            pool.shutdownNow();
        }

        assertThat(results.stream().flatMap(Optional::stream)).singleElement()
                .isInstanceOfSatisfying(SlotUnavailableException.class,
                        rejected -> assertThat(rejected).hasCauseInstanceOf(DuplicateKeyException.class));
        assertThat(count("scheduling.appointments")).isEqualTo(1);
        assertThat(count("payment.payments")).isEqualTo(1);
    }

    @Test
    void aPatientCannotBookTwoProfessionalsAtTheSameTime() {
        UUID patient = UUID.randomUUID();
        UUID otherUnit = insertCareUnit("Odontología");
        UUID otherProfessional = insertProfessional(otherUnit);
        bookAppointment.book(command(patient, STUDENT, professional, careUnit));

        assertThatThrownBy(() -> bookAppointment.book(command(patient, STUDENT, otherProfessional, otherUnit)))
                .isInstanceOf(SlotUnavailableException.class)
                .hasMessageContaining("patient already has");

        assertThat(count("scheduling.appointments")).isEqualTo(1);
    }

    private Optional<RuntimeException> tryToBook() {
        try {
            bookAppointment.book(command(UUID.randomUUID(), EMPLOYEE, professional, careUnit));
            return Optional.empty();
        } catch (RuntimeException rejected) {
            return Optional.of(rejected);
        }
    }

    private static BookAppointmentCommand command(
            UUID patient, PatientEmail email, UUID professionalId, UUID careUnitId) {
        return new BookAppointmentCommand(patient, email, professionalId, careUnitId, NINE);
    }

    private List<String> savedAppointments() {
        return jdbc.sql("SELECT id || ' ' || status || ' ' || billing_mode FROM scheduling.appointments")
                .query(String.class).list();
    }

    private long count(String table) {
        return jdbc.sql("SELECT count(*) FROM " + table).query(Long.class).single();
    }

    private UUID insertCareUnit(String name) {
        UUID id = UUID.randomUUID();
        jdbc.sql("INSERT INTO catalog.care_units (id, name, type) VALUES (:id, :name, 'CONSULTATION')")
                .param("id", id).param("name", name).update();
        return id;
    }

    /** Inserts a professional who works on Mondays from 08:00 to 12:00. */
    private UUID insertProfessional(UUID careUnitId) {
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO catalog.professionals (id, user_id, care_unit_id, display_name)
                VALUES (:id, :userId, :careUnitId, 'Dra. Ana Torres')
                """)
                .param("id", id).param("userId", UUID.randomUUID()).param("careUnitId", careUnitId).update();
        jdbc.sql("""
                INSERT INTO catalog.working_schedules (id, professional_id, day_of_week, start_time, end_time, active)
                VALUES (:id, :professionalId, 1, '08:00', '12:00', TRUE)
                """)
                .param("id", UUID.randomUUID()).param("professionalId", id).update();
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
