package ec.edu.uce.hospitaldia.backend.integration;

import static java.util.concurrent.TimeUnit.MILLISECONDS;
import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import ec.edu.uce.hospitaldia.catalog.application.CareUnitCommand;
import ec.edu.uce.hospitaldia.catalog.application.ConfiguredTariff;
import ec.edu.uce.hospitaldia.catalog.application.ManageCareUnit;
import ec.edu.uce.hospitaldia.scheduling.application.BookAppointment;
import ec.edu.uce.hospitaldia.scheduling.application.BookAppointmentCommand;
import ec.edu.uce.hospitaldia.scheduling.application.BookingPersistence;
import ec.edu.uce.hospitaldia.scheduling.application.ClosedDayLock;
import ec.edu.uce.hospitaldia.scheduling.application.MissingServiceTariffException;
import ec.edu.uce.hospitaldia.scheduling.application.OccupiedSlotsReader;
import ec.edu.uce.hospitaldia.scheduling.application.PatientEmail;
import ec.edu.uce.hospitaldia.scheduling.application.SlotUnavailableException;
import ec.edu.uce.hospitaldia.scheduling.domain.Appointment;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.locks.LockSupport;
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
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * DP-142: books through the real Scheduling, Catalog, Identity and Payment adapters on PostgreSQL 15.
 * DP-136: a closure and a booking of the same day are serialized by the day lock (BR-14).
 * DP-164: the tariff is the one configured in Catalog, and changing it keeps the price already booked.
 * Only the clock is replaced. The tests are not transactional, so the commits and rollbacks are those
 * of the use case.
 *
 * <p>DP-138 race harness: the races are reproducible because each test controls the order of the
 * transactions instead of relying on timing. A {@link CountDownLatch} starts two bookings together, a
 * {@link CyclicBarrier} in the occupied-slots read makes both read before either one inserts, and
 * {@code pg_locks} shows when a transaction is really waiting for an advisory lock. Run them with
 * {@code ./mvnw test -Dtest=BookAppointmentIntegrationTests} (Docker is required).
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
    /** The Monday of the bookings, as a Guayaquil date. */
    private static final LocalDate MONDAY = LocalDate.of(2027, 3, 1);
    private static final PatientEmail STUDENT = new PatientEmail("sofia.student@uce-demo.test", true);
    private static final PatientEmail EMPLOYEE = new PatientEmail("mateo.employee@uce-demo.test", true);

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:15-alpine");

    @Autowired
    private BookAppointment bookAppointment;

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private ManageCareUnit manageCareUnit;

    @MockitoSpyBean
    private OccupiedSlotsReader occupiedSlots;

    @MockitoSpyBean
    private BookingPersistence bookingPersistence;

    @Autowired
    private ClosedDayLock closedDayLock;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private UUID careUnit;
    private UUID professional;

    @BeforeEach
    void setUpCatalogAndRoster() {
        jdbc.sql("""
                TRUNCATE scheduling.appointments, payment.payments, identity.student_roster,
                    catalog.working_schedules, catalog.professionals, catalog.care_units, catalog.closed_days
                """).update();
        jdbc.sql("INSERT INTO identity.student_roster (email, active) VALUES (?, TRUE)")
                .param(STUDENT.address()).update();
        careUnit = insertCareUnit("Medicina General");
        professional = insertProfessional(careUnit);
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
    void changingOrRemovingTheTariffKeepsThePriceAlreadyBooked() {
        Appointment booked = bookAppointment.book(command(UUID.randomUUID(), EMPLOYEE, professional, careUnit));
        assertThat(savedAppointments()).containsExactly(booked.id() + " PENDING SANDBOX_PAYMENT_REQUIRED");
        assertThat(paymentOf(booked)).isEqualTo("1500 USD PENDING");

        configureTariff(Optional.of(new ConfiguredTariff(2500, "USD")));
        Appointment bookedLater = bookAppointment.book(new BookAppointmentCommand(
                UUID.randomUUID(), EMPLOYEE, professional, careUnit, NINE.plus(Duration.ofMinutes(15))));
        assertThat(paymentOf(bookedLater)).isEqualTo("2500 USD PENDING");
        assertThat(paymentOf(booked)).isEqualTo("1500 USD PENDING");

        configureTariff(Optional.empty());
        assertThatThrownBy(() -> bookAppointment.book(new BookAppointmentCommand(
                UUID.randomUUID(), EMPLOYEE, professional, careUnit, NINE.plus(Duration.ofMinutes(30)))))
                .isInstanceOf(MissingServiceTariffException.class);
        assertThat(paymentOf(booked)).isEqualTo("1500 USD PENDING");
        assertThat(paymentOf(bookedLater)).isEqualTo("2500 USD PENDING");
        assertThat(count("scheduling.appointments")).isEqualTo(2);
        assertThat(count("payment.payments")).isEqualTo(2);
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

    @Test
    void aPatientBookingTwoProfessionalsAtTheSameTimeTogetherGetsOnlyOne() throws Exception {
        UUID patient = UUID.randomUUID();
        UUID otherUnit = insertCareUnit("Odontología");
        UUID otherProfessional = insertProfessional(otherUnit);
        // Both start together; the patient lock makes the second one wait for the first commit.
        CountDownLatch start = new CountDownLatch(1);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        List<Optional<RuntimeException>> results;
        try {
            Future<Optional<RuntimeException>> first = pool.submit(() -> {
                start.await();
                return tryBooking(command(patient, STUDENT, professional, careUnit));
            });
            Future<Optional<RuntimeException>> second = pool.submit(() -> {
                start.await();
                return tryBooking(command(patient, STUDENT, otherProfessional, otherUnit));
            });
            start.countDown();
            results = List.of(first.get(60, SECONDS), second.get(60, SECONDS));
        } finally {
            pool.shutdownNow();
        }

        assertThat(results.stream().flatMap(Optional::stream)).singleElement()
                .isInstanceOf(SlotUnavailableException.class);
        assertThat(count("scheduling.appointments")).isEqualTo(1);
    }

    @Test
    void adjacentSlotsOfTheSameProfessionalCanBeBookedTogether() throws Exception {
        // Both bookings hold the shared day lock at the same time and read before either one inserts.
        CyclicBarrier bothReadTheSlots = new CyclicBarrier(2);
        doAnswer(invocation -> {
            Object occupied = invocation.callRealMethod();
            bothReadTheSlots.await(30, SECONDS);
            return occupied;
        }).when(occupiedSlots).occupiedSlotsOf(any(), any(), any());

        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<Appointment> nine = pool.submit(() -> bookAppointment.book(new BookAppointmentCommand(
                    UUID.randomUUID(), STUDENT, professional, careUnit, NINE)));
            Future<Appointment> nineFifteen = pool.submit(() -> bookAppointment.book(new BookAppointmentCommand(
                    UUID.randomUUID(), STUDENT, professional, careUnit, NINE.plus(Duration.ofMinutes(15)))));
            nine.get(60, SECONDS);
            nineFifteen.get(60, SECONDS);
        } finally {
            pool.shutdownNow();
        }

        assertThat(count("scheduling.appointments")).isEqualTo(2);
    }

    @Test
    void theClosureListsOnlyTheActiveAppointmentsOfThatGuayaquilDay() {
        UUID mondayMorning = insertAppointment(Instant.parse("2027-03-01T13:00:00Z"), "CONFIRMED");
        UUID mondayEvening = insertAppointment(Instant.parse("2027-03-02T01:00:00Z"), "PENDING"); // Tuesday in UTC
        insertAppointment(Instant.parse("2027-03-01T14:00:00Z"), "CANCELLED");
        insertAppointment(Instant.parse("2027-03-01T04:00:00Z"), "CONFIRMED"); // Sunday 23:00 in Guayaquil
        insertAppointment(Instant.parse("2027-03-02T13:00:00Z"), "CONFIRMED"); // Tuesday

        List<UUID> affected = new TransactionTemplate(transactionManager)
                .execute(status -> closedDayLock.lockForClosure(MONDAY));

        assertThat(affected).containsExactly(mondayMorning, mondayEvening);
    }

    @Test
    void aClosureCommittedFirstRejectsTheBookingOfThatDay() throws Exception {
        TransactionTemplate closureTransaction = new TransactionTemplate(transactionManager);
        ExecutorService pool = Executors.newSingleThreadExecutor();
        Optional<RuntimeException> result;
        try {
            Future<Optional<RuntimeException>> booking = closureTransaction.execute(status -> {
                closedDayLock.lockForClosure(MONDAY);
                insertClosedDay(MONDAY);
                Future<Optional<RuntimeException>> waiting = pool.submit(this::tryToBook);
                awaitATransactionWaitingForTheDayLock();
                return waiting; // the closure commits here, while the booking waits
            });
            result = booking.get(60, SECONDS);
        } finally {
            pool.shutdownNow();
        }

        assertThat(result).hasValueSatisfying(rejected ->
                assertThat(rejected).isInstanceOf(SlotUnavailableException.class));
        assertThat(count("scheduling.appointments")).isZero();
    }

    @Test
    void aBookingCommittedFirstAppearsInTheAffectedListOfTheClosure() throws Exception {
        CountDownLatch saved = new CountDownLatch(1);
        CountDownLatch closureWaits = new CountDownLatch(1);
        doAnswer(invocation -> {
            invocation.callRealMethod();
            saved.countDown();
            closureWaits.await(30, SECONDS); // keeps the booking transaction open
            return null;
        }).when(bookingPersistence).save(any());

        TransactionTemplate closureTransaction = new TransactionTemplate(transactionManager);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        Appointment booked;
        List<UUID> affected;
        try {
            Future<Appointment> booking = pool.submit(() ->
                    bookAppointment.book(command(UUID.randomUUID(), STUDENT, professional, careUnit)));
            assertThat(saved.await(30, SECONDS)).isTrue();
            Future<List<UUID>> closure = pool.submit(() -> closureTransaction.execute(status -> {
                List<UUID> appointmentsOfTheDay = closedDayLock.lockForClosure(MONDAY);
                insertClosedDay(MONDAY);
                return appointmentsOfTheDay;
            }));
            awaitATransactionWaitingForTheDayLock();
            closureWaits.countDown();
            booked = booking.get(60, SECONDS);
            affected = closure.get(60, SECONDS);
        } finally {
            pool.shutdownNow();
        }

        assertThat(affected).containsExactly(booked.id());
        assertThat(savedAppointments()).containsExactly(booked.id() + " CONFIRMED FREE_STUDENT");
    }

    private Optional<RuntimeException> tryToBook() {
        return tryBooking(command(UUID.randomUUID(), EMPLOYEE, professional, careUnit));
    }

    private Optional<RuntimeException> tryBooking(BookAppointmentCommand command) {
        try {
            bookAppointment.book(command);
            return Optional.empty();
        } catch (RuntimeException rejected) {
            return Optional.of(rejected);
        }
    }

    private static BookAppointmentCommand command(
            UUID patient, PatientEmail email, UUID professionalId, UUID careUnitId) {
        return new BookAppointmentCommand(patient, email, professionalId, careUnitId, NINE);
    }

    /** Inserts an appointment directly, with its own patient, professional and care unit. */
    private UUID insertAppointment(Instant start, String status) {
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO scheduling.appointments
                    (id, patient_id, professional_id, care_unit_id, start_time, end_time, status, billing_mode)
                VALUES (:id, :patientId, :professionalId, :careUnitId, :start, :end, :status, 'FREE_STUDENT')
                """)
                .param("id", id)
                .param("patientId", UUID.randomUUID())
                .param("professionalId", UUID.randomUUID())
                .param("careUnitId", UUID.randomUUID())
                .param("start", start.atOffset(ZoneOffset.UTC))
                .param("end", start.plus(Duration.ofMinutes(15)).atOffset(ZoneOffset.UTC))
                .param("status", status)
                .update();
        return id;
    }

    private void insertClosedDay(LocalDate day) {
        jdbc.sql("INSERT INTO catalog.closed_days (id, closed_date) VALUES (:id, :day)")
                .param("id", UUID.randomUUID()).param("day", day).update();
    }

    /** Waits until another transaction is blocked on an advisory lock, here the day lock. */
    private void awaitATransactionWaitingForTheDayLock() {
        long deadline = System.nanoTime() + SECONDS.toNanos(30);
        while (jdbc.sql("SELECT count(*) FROM pg_locks WHERE locktype = 'advisory' AND NOT granted")
                .query(Long.class).single() == 0) {
            if (System.nanoTime() > deadline) {
                throw new AssertionError("No transaction waited for the day lock");
            }
            LockSupport.parkNanos(MILLISECONDS.toNanos(100));
        }
    }

    private void configureTariff(Optional<ConfiguredTariff> tariff) {
        manageCareUnit.update(careUnit, new CareUnitCommand("Medicina General", "", "CONSULTATION", tariff));
    }

    /** The price captured at booking is stored in the payment of the appointment. */
    private String paymentOf(Appointment appointment) {
        return jdbc.sql("SELECT amount_minor || ' ' || currency || ' ' || status FROM payment.payments"
                        + " WHERE appointment_id = :id")
                .param("id", appointment.id()).query(String.class).single();
    }

    private List<String> savedAppointments() {
        return jdbc.sql("SELECT id || ' ' || status || ' ' || billing_mode FROM scheduling.appointments")
                .query(String.class).list();
    }

    private long count(String table) {
        return jdbc.sql("SELECT count(*) FROM " + table).query(Long.class).single();
    }

    /** Inserts a care unit with a tariff of 15.00 USD. */
    private UUID insertCareUnit(String name) {
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO catalog.care_units (id, name, type, demo_tariff_minor, demo_tariff_currency)
                VALUES (:id, :name, 'CONSULTATION', 1500, 'USD')
                """)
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
