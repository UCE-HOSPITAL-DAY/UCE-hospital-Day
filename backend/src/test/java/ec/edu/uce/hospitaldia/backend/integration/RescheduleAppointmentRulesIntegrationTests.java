package ec.edu.uce.hospitaldia.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import ec.edu.uce.hospitaldia.scheduling.application.RescheduleAppointment;
import ec.edu.uce.hospitaldia.scheduling.application.SlotUnavailableException;
import ec.edu.uce.hospitaldia.scheduling.domain.ReplacementOutsideBookingWindowException;
import ec.edu.uce.hospitaldia.scheduling.domain.RescheduleDeadlinePassedException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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
 * Patient rescheduling rules through the real adapters on PostgreSQL 15, with a clock the tests move: the
 * 30-minute deadline of the original time, the 1 to 24 hour window of the new time, the quota without the
 * appointment itself, occupied and closed replacements, and concurrent commands. A success moves the same
 * appointment and raises its revision once; every rejection keeps the original time, data and revision and
 * stores no event. Only synthetic data is used.
 */
@SpringBootTest(classes = BackendApplication.class, properties = "spring.flyway.enabled=true")
@ActiveProfiles("test")
@Import(RescheduleAppointmentRulesIntegrationTests.MovableClockConfiguration.class)
@DirtiesContext
@Testcontainers
class RescheduleAppointmentRulesIntegrationTests {

    /** Monday 07:00 in Guayaquil. */
    private static final Instant MONDAY_0700 = Instant.parse("2027-03-01T12:00:00Z");
    /** Monday 09:00 in Guayaquil: the original time. */
    private static final Instant ORIGINAL = Instant.parse("2027-03-01T14:00:00Z");
    /** Monday 10:00 in Guayaquil: a free new time. */
    private static final Instant MONDAY_1000 = Instant.parse("2027-03-01T15:00:00Z");
    /** Tuesday 08:00 in Guayaquil. */
    private static final Instant TUESDAY_0800 = Instant.parse("2027-03-02T13:00:00Z");
    private static final Instant DEADLINE = ORIGINAL.minus(Duration.ofMinutes(30));
    private static final MovableClock CLOCK = new MovableClock(MONDAY_0700);

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:15-alpine");

    @Autowired
    private RescheduleAppointment rescheduleAppointment;

    @Autowired
    private JdbcClient jdbc;

    private final UUID patient = UUID.randomUUID();
    private final UUID careUnit = UUID.randomUUID();
    private final UUID professional = UUID.randomUUID();
    private UUID appointment;

    @BeforeEach
    void aConfirmedAppointmentWithAProfessionalWhoWorksMondayAndTuesdayMornings() {
        jdbc.sql("""
                TRUNCATE scheduling.appointments, scheduling.appointment_events, payment.payments,
                    catalog.working_schedules, catalog.professionals, catalog.care_units, catalog.closed_days
                """).update();
        CLOCK.set(MONDAY_0700);
        jdbc.sql("INSERT INTO catalog.care_units (id, name, type) VALUES (:id, 'Medicina General', 'CONSULTATION')")
                .param("id", careUnit).update();
        jdbc.sql("""
                INSERT INTO catalog.professionals (id, user_id, care_unit_id, display_name)
                VALUES (:id, :userId, :careUnitId, 'Dra. Ana Torres')
                """)
                .param("id", professional).param("userId", UUID.randomUUID()).param("careUnitId", careUnit).update();
        for (int isoDay : List.of(1, 2)) {
            jdbc.sql("""
                    INSERT INTO catalog.working_schedules
                        (id, professional_id, day_of_week, start_time, end_time, active)
                    VALUES (:id, :professionalId, :day, '08:00', '12:00', TRUE)
                    """)
                    .param("id", UUID.randomUUID()).param("professionalId", professional).param("day", isoDay).update();
        }
        appointment = insertConfirmed(patient, careUnit, ORIGINAL);
    }

    @Test
    void exactlyThirtyMinutesBeforeTheOriginalTimeTheSameAppointmentMovesOnce() {
        CLOCK.set(DEADLINE);

        rescheduleAppointment.reschedule(appointment, patient, MONDAY_1000);

        assertThat(stored()).isEqualTo(new Stored(
                appointment, professional, careUnit, MONDAY_1000, "CONFIRMED", "FREE_STUDENT", 1));
        assertThat(events()).isEqualTo(1);
        assertThat(payments()).isZero();
    }

    @Test
    void oneSecondAfterTheDeadlineTheOriginalTimeIsKept() {
        CLOCK.set(DEADLINE.plusSeconds(1));

        assertUnchangedAfter(RescheduleDeadlinePassedException.class, MONDAY_1000);
    }

    @Test
    void aNewTimeExactlyOneHourAheadIsAccepted() {
        Instant oneHourAhead = MONDAY_0700.plus(Duration.ofHours(1));

        rescheduleAppointment.reschedule(appointment, patient, oneHourAhead);

        assertThat(stored().start()).isEqualTo(oneHourAhead);
        assertThat(stored().revision()).isEqualTo(1);
    }

    @Test
    void aNewTimeExactlyTwentyFourHoursAheadIsAccepted() {
        CLOCK.set(TUESDAY_0800.minus(Duration.ofHours(24)));

        rescheduleAppointment.reschedule(appointment, patient, TUESDAY_0800);

        assertThat(stored().start()).isEqualTo(TUESDAY_0800);
    }

    @ParameterizedTest
    @ValueSource(longs = {45, 24 * 60 + 15})
    void aNewTimeOutsideTheWindowKeepsTheOriginalTime(long minutesAhead) {
        assertUnchangedAfter(
                ReplacementOutsideBookingWindowException.class, MONDAY_0700.plus(Duration.ofMinutes(minutesAhead)));
    }

    @Test
    void theAppointmentDoesNotCountAgainstItsOwnQuota() {
        // The patient already has the maximum of two active appointments, this one included.
        insertConfirmed(patient, UUID.randomUUID(), TUESDAY_0800);

        rescheduleAppointment.reschedule(appointment, patient, MONDAY_1000);

        assertThat(stored().start()).isEqualTo(MONDAY_1000);
    }

    @Test
    void anOccupiedNewTimeKeepsTheOriginalTime() {
        insertConfirmed(UUID.randomUUID(), careUnit, MONDAY_1000);

        assertUnchangedAfter(SlotUnavailableException.class, MONDAY_1000);
    }

    @Test
    void aNewTimeOnAClosedDayKeepsTheOriginalTime() {
        CLOCK.set(TUESDAY_0800.minus(Duration.ofHours(24)));
        jdbc.sql("INSERT INTO catalog.closed_days (id, closed_date) VALUES (:id, :day)")
                .param("id", UUID.randomUUID())
                .param("day", TUESDAY_0800.atZone(ZoneId.of("America/Guayaquil")).toLocalDate())
                .update();

        assertUnchangedAfter(SlotUnavailableException.class, TUESDAY_0800);
    }

    @Test
    void twoCommandsForTheSameNewTimeMoveTheAppointmentOnce() throws Exception {
        CountDownLatch ready = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            List<CompletableFuture<Throwable>> attempts = List.of(attempt(pool, ready), attempt(pool, ready));
            ready.countDown();
            List<Throwable> results = attempts.stream().map(CompletableFuture::join).toList();

            assertThat(results).filteredOn(result -> result == null).hasSize(1);
            assertThat(results).filteredOn(result -> result != null)
                    .singleElement()
                    .isInstanceOf(SlotUnavailableException.class);
        } finally {
            pool.shutdown();
            assertThat(pool.awaitTermination(30, TimeUnit.SECONDS)).isTrue();
        }

        assertThat(stored().start()).isEqualTo(MONDAY_1000);
        assertThat(stored().revision()).isEqualTo(1);
        assertThat(events()).isEqualTo(1);
    }

    /** Asserts the command fails and the appointment, its revision and its events stay as they were. */
    private void assertUnchangedAfter(Class<? extends RuntimeException> rejection, Instant newStart) {
        Stored before = stored();

        assertThatThrownBy(() -> rescheduleAppointment.reschedule(appointment, patient, newStart))
                .isInstanceOf(rejection);

        assertThat(stored()).isEqualTo(before);
        assertThat(before.start()).isEqualTo(ORIGINAL);
        assertThat(before.revision()).isZero();
        assertThat(events()).isZero();
    }

    /** Moves the appointment to MONDAY_1000 once both workers are ready; gives null on success or the failure. */
    private CompletableFuture<Throwable> attempt(ExecutorService pool, CountDownLatch ready) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                ready.await();
                rescheduleAppointment.reschedule(appointment, patient, MONDAY_1000);
                return null;
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                return interrupted;
            } catch (RuntimeException failure) {
                return failure;
            }
        }, pool);
    }

    private UUID insertConfirmed(UUID owner, UUID unit, Instant start) {
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO scheduling.appointments
                    (id, patient_id, professional_id, care_unit_id, start_time, end_time, status, billing_mode)
                VALUES (:id, :patientId, :professionalId, :careUnitId, :start, :end, 'CONFIRMED', 'FREE_STUDENT')
                """)
                .param("id", id)
                .param("patientId", owner)
                .param("professionalId", professional)
                .param("careUnitId", unit)
                .param("start", start.atOffset(ZoneOffset.UTC))
                .param("end", start.plus(Duration.ofMinutes(15)).atOffset(ZoneOffset.UTC))
                .update();
        return id;
    }

    private Stored stored() {
        return jdbc.sql("""
                SELECT id, professional_id, care_unit_id, start_time, status, billing_mode, schedule_revision
                FROM scheduling.appointments WHERE id = :id
                """)
                .param("id", appointment)
                .query((rs, rowNum) -> new Stored(
                        rs.getObject("id", UUID.class),
                        rs.getObject("professional_id", UUID.class),
                        rs.getObject("care_unit_id", UUID.class),
                        rs.getObject("start_time", OffsetDateTime.class).toInstant(),
                        rs.getString("status"),
                        rs.getString("billing_mode"),
                        rs.getLong("schedule_revision")))
                .single();
    }

    private long events() {
        return jdbc.sql("SELECT count(*) FROM scheduling.appointment_events WHERE appointment_id = :id")
                .param("id", appointment)
                .query(Long.class)
                .single();
    }

    private long payments() {
        return jdbc.sql("SELECT count(*) FROM payment.payments").query(Long.class).single();
    }

    /** The stored columns a rescheduling may or may not change. */
    private record Stored(
            UUID id, UUID professional, UUID careUnit, Instant start, String status, String billing, long revision) {
    }

    /** A clock the tests move; every bean reads it as the backend clock. */
    static final class MovableClock extends Clock {

        private final AtomicReference<Instant> now;

        MovableClock(Instant start) {
            this.now = new AtomicReference<>(start);
        }

        void set(Instant instant) {
            now.set(instant);
        }

        @Override
        public Instant instant() {
            return now.get();
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return Clock.fixed(instant(), zone);
        }
    }

    @TestConfiguration
    static class MovableClockConfiguration {

        @Bean
        @Primary
        Clock movableClock() {
            return CLOCK;
        }
    }
}
