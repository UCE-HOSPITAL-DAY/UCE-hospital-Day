package ec.edu.uce.hospitaldia.scheduling.infrastructure;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import ec.edu.uce.hospitaldia.scheduling.application.PatientQuotaLock;
import ec.edu.uce.hospitaldia.scheduling.domain.PatientQuota;
import ec.edu.uce.hospitaldia.scheduling.domain.PatientQuotaExceededException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@JdbcTest(properties = "spring.flyway.enabled=true")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ContextConfiguration(classes = BackendApplication.class)
@Import({JdbcPatientQuotaLock.class, JdbcPatientQuotaLockTests.TestClockConfig.class})
@ActiveProfiles("test")
@Testcontainers
class JdbcPatientQuotaLockTests {

    private static final ZoneId GUAYAQUIL = ZoneId.of("America/Guayaquil");
    /** Before every appointment below, so all of them have not ended yet (DP-352). */
    private static final Instant NOW = Instant.parse("2026-12-27T12:00:00Z");
    private static final UUID UNIT = UUID.randomUUID();
    private static final Instant MONDAY_EIGHT = Instant.parse("2026-12-28T13:00:00Z");
    private static final Instant TUESDAY_EIGHT = Instant.parse("2026-12-29T13:00:00Z");
    private static final Instant WEDNESDAY_EIGHT = Instant.parse("2026-12-30T13:00:00Z");

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:15-alpine");

    @Autowired
    private PatientQuotaLock quotaLock;

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private MovableClock clock;

    @BeforeEach
    void startBeforeEveryAppointment() {
        clock.set(NOW);
    }

    // DP-353: only appointments that have not ended by the backend clock count (DP-352).

    @Test
    void finishedPendingAndConfirmedAppointmentsAreNotCounted() {
        UUID patient = UUID.randomUUID();
        insert(patient, MONDAY_EIGHT, "CONFIRMED");
        insert(patient, MONDAY_EIGHT.plusSeconds(900), "PENDING");
        clock.set(MONDAY_EIGHT.plusSeconds(3600));

        assertThat(quotaLock.lockAndRead(patient, UNIT, localDay(MONDAY_EIGHT), null))
                .isEqualTo(new PatientQuota(0, 0));
    }

    @Test
    void anAppointmentEndingExactlyNowIsNotCounted() {
        UUID patient = UUID.randomUUID();
        insert(patient, MONDAY_EIGHT, "CONFIRMED");
        clock.set(MONDAY_EIGHT.plusSeconds(900));

        assertThat(quotaLock.lockAndRead(patient, UNIT, localDay(MONDAY_EIGHT), null))
                .isEqualTo(new PatientQuota(0, 0));
    }

    @Test
    void anAppointmentInProgressIsCounted() {
        UUID patient = UUID.randomUUID();
        insert(patient, MONDAY_EIGHT, "CONFIRMED");
        clock.set(MONDAY_EIGHT.plusSeconds(300));

        assertThat(quotaLock.lockAndRead(patient, UNIT, localDay(MONDAY_EIGHT), null))
                .isEqualTo(new PatientQuota(1, 1));
    }

    @Test
    void aFutureAppointmentIsCountedNextToAFinishedOne() {
        UUID patient = UUID.randomUUID();
        insert(patient, MONDAY_EIGHT, "CONFIRMED");
        insert(patient, TUESDAY_EIGHT, "CONFIRMED");
        clock.set(MONDAY_EIGHT.plusSeconds(3600));

        // The total counts only Tuesday; Monday's unit and day count is empty because it has ended.
        assertThat(quotaLock.lockAndRead(patient, UNIT, localDay(MONDAY_EIGHT), null))
                .isEqualTo(new PatientQuota(1, 0));
        assertThat(quotaLock.lockAndRead(patient, UNIT, localDay(TUESDAY_EIGHT), null))
                .isEqualTo(new PatientQuota(1, 1));
    }

    @Test
    void theExcludedAppointmentIsStillLeftOutWithFinishedOnes() {
        UUID patient = UUID.randomUUID();
        insert(patient, MONDAY_EIGHT, "CONFIRMED");
        UUID moved = insert(patient, TUESDAY_EIGHT, "CONFIRMED");
        clock.set(MONDAY_EIGHT.plusSeconds(3600));

        assertThat(quotaLock.lockAndRead(patient, UNIT, localDay(TUESDAY_EIGHT), moved))
                .isEqualTo(new PatientQuota(0, 0));
    }

    @Test
    void countsOnlyPendingAndConfirmedAppointments() {
        UUID patient = UUID.randomUUID();
        insert(patient, MONDAY_EIGHT, "CONFIRMED");
        insert(patient, TUESDAY_EIGHT, "PENDING");
        insert(patient, WEDNESDAY_EIGHT, "CANCELLED");
        insert(patient, WEDNESDAY_EIGHT.plusSeconds(900), "ATTENDED");

        assertThat(quotaLock.lockAndRead(patient, UNIT, localDay(MONDAY_EIGHT), null))
                .isEqualTo(new PatientQuota(2, 1));
    }

    @Test
    void theSameUnitAndDayUsesTheGuayaquilDate() {
        UUID patient = UUID.randomUUID();
        Instant mondayElevenPmInGuayaquil = Instant.parse("2026-12-29T04:00:00Z");
        insert(patient, mondayElevenPmInGuayaquil, "CONFIRMED");

        assertThat(quotaLock.lockAndRead(patient, UNIT, LocalDate.of(2026, 12, 28), null).activeSameUnitAndDay())
                .isEqualTo(1);
        assertThat(quotaLock.lockAndRead(patient, UNIT, LocalDate.of(2026, 12, 29), null).activeSameUnitAndDay())
                .isZero();
    }

    @Test
    void theAppointmentBeingRescheduledIsNotCounted() {
        UUID patient = UUID.randomUUID();
        UUID moved = insert(patient, MONDAY_EIGHT, "CONFIRMED");

        assertThat(quotaLock.lockAndRead(patient, UNIT, localDay(MONDAY_EIGHT), moved))
                .isEqualTo(new PatientQuota(0, 0));
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void refusesToRunOutsideATransaction() {
        assertThatThrownBy(() -> quotaLock.lockAndRead(UUID.randomUUID(), UNIT, localDay(MONDAY_EIGHT), null))
                .isInstanceOf(IllegalTransactionStateException.class);
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void twoSimultaneousBookingsCannotBothPassAQuotaThatAdmitsOnlyOne() throws Exception {
        UUID patient = UUID.randomUUID();
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        transaction.executeWithoutResult(status -> insert(patient, MONDAY_EIGHT, "CONFIRMED"));

        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<Boolean> first = pool.submit(() -> book(transaction, start, patient, TUESDAY_EIGHT));
            Future<Boolean> second = pool.submit(() -> book(transaction, start, patient, WEDNESDAY_EIGHT));
            start.countDown();

            assertThat(List.of(first.get(30, SECONDS), second.get(30, SECONDS)))
                    .containsExactlyInAnyOrder(true, false);
        } finally {
            pool.shutdownNow();
        }
        assertThat(jdbc.sql("""
                SELECT count(*) FROM scheduling.appointments
                WHERE patient_id = :patient AND status IN ('PENDING', 'CONFIRMED')
                """).param("patient", patient).query(Long.class).single()).isEqualTo(2);
    }

    /** One booking in its own transaction: lock, check the quota, wait a little and insert. */
    private boolean book(TransactionTemplate transaction, CountDownLatch start, UUID patient, Instant slotStart)
            throws InterruptedException {
        start.await();
        try {
            transaction.executeWithoutResult(status -> {
                quotaLock.lockAndRead(patient, UNIT, localDay(slotStart), null).requireRoomForOneMore();
                pause();
                insert(patient, slotStart, "PENDING");
            });
            return true;
        } catch (PatientQuotaExceededException rejected) {
            return false;
        }
    }

    // Widens the race window: without the lock, both bookings would read the same count here.
    private static void pause() {
        try {
            Thread.sleep(300);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    private static LocalDate localDay(Instant instant) {
        return LocalDate.ofInstant(instant, GUAYAQUIL);
    }

    private UUID insert(UUID patient, Instant start, String status) {
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO scheduling.appointments
                    (id, patient_id, professional_id, care_unit_id, start_time, end_time, status, billing_mode)
                VALUES (:id, :patient, :professional, :unit, :start, :end, :status, 'FREE_STUDENT')
                """)
                .param("id", id)
                .param("patient", patient)
                .param("professional", UUID.randomUUID())
                .param("unit", UNIT)
                .param("start", start.atOffset(ZoneOffset.UTC))
                .param("end", start.plusSeconds(900).atOffset(ZoneOffset.UTC))
                .param("status", status)
                .update();
        return id;
    }

    @TestConfiguration
    static class TestClockConfig {

        @Bean
        @Primary
        MovableClock movableClock() {
            return new MovableClock(NOW);
        }
    }

    /** A clock the tests can move; JdbcPatientQuotaLock reads it on every call. */
    static final class MovableClock extends Clock {

        private volatile Instant now;

        MovableClock(Instant now) {
            this.now = now;
        }

        void set(Instant instant) {
            now = instant;
        }

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }
}
