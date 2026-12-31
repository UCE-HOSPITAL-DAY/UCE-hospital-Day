package ec.edu.uce.hospitaldia.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import ec.edu.uce.hospitaldia.scheduling.application.CancelAppointment;
import ec.edu.uce.hospitaldia.scheduling.application.PatientQuotaLock;
import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentNotActiveException;
import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentNotOwnedException;
import ec.edu.uce.hospitaldia.scheduling.domain.CancellationDeadlinePassedException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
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
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Patient cancellation rules through the real Scheduling and Payment adapters on PostgreSQL 15, with a
 * clock the tests move: the 30-minute deadline (BR-06), ownership, terminal states, slot and quota release,
 * and repeated or concurrent commands. Every rejection leaves the appointment and its events untouched.
 * Only synthetic data is used.
 */
@SpringBootTest(classes = BackendApplication.class, properties = "spring.flyway.enabled=true")
@ActiveProfiles("test")
@Import(CancelAppointmentRulesIntegrationTests.MovableClockConfiguration.class)
@DirtiesContext
@Testcontainers
class CancelAppointmentRulesIntegrationTests {

    private static final Instant START = Instant.parse("2027-03-01T14:00:00Z");
    private static final Instant DEADLINE = START.minus(Duration.ofMinutes(30));
    private static final MovableClock CLOCK = new MovableClock(DEADLINE.minus(Duration.ofHours(2)));

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:15-alpine");

    @Autowired
    private CancelAppointment cancelAppointment;

    @Autowired
    private PatientQuotaLock patientQuota;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private JdbcClient jdbc;

    private final UUID patient = UUID.randomUUID();
    private final UUID professional = UUID.randomUUID();
    private final UUID careUnit = UUID.randomUUID();

    @BeforeEach
    void anEmptySchedule() {
        jdbc.sql("TRUNCATE scheduling.appointments, scheduling.appointment_events, payment.payments").update();
        CLOCK.set(DEADLINE.minus(Duration.ofHours(2)));
    }

    @Test
    void exactlyThirtyMinutesBeforeTheStartTheCancellationIsAccepted() {
        UUID appointment = anAppointment("CONFIRMED");
        CLOCK.set(DEADLINE);

        cancelAppointment.cancel(appointment, patient);

        assertThat(state(appointment)).isEqualTo("CANCELLED PATIENT_REQUEST");
        assertThat(events(appointment)).isEqualTo(1);
    }

    @Test
    void oneSecondAfterTheDeadlineTheCancellationIsRejectedAndNothingChanges() {
        UUID appointment = anAppointment("CONFIRMED");
        CLOCK.set(DEADLINE.plusSeconds(1));

        assertThatThrownBy(() -> cancelAppointment.cancel(appointment, patient))
                .isInstanceOf(CancellationDeadlinePassedException.class);

        assertThat(state(appointment)).isEqualTo("CONFIRMED null");
        assertThat(events(appointment)).isZero();
    }

    @Test
    void anotherPatientCannotCancelTheAppointment() {
        UUID appointment = anAppointment("CONFIRMED");

        assertThatThrownBy(() -> cancelAppointment.cancel(appointment, UUID.randomUUID()))
                .isInstanceOf(AppointmentNotOwnedException.class);

        assertThat(state(appointment)).isEqualTo("CONFIRMED null");
        assertThat(events(appointment)).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"ATTENDED", "NO_SHOW", "CANCELLED"})
    void aFinishedAppointmentStaysAsItWas(String status) {
        UUID appointment = anAppointment(status);

        assertThatThrownBy(() -> cancelAppointment.cancel(appointment, patient))
                .isInstanceOf(AppointmentNotActiveException.class);

        assertThat(state(appointment)).isEqualTo(status + " null");
        assertThat(events(appointment)).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"PENDING", "CONFIRMED"})
    void aCancelledAppointmentReleasesItsSlotAndThePatientQuota(String status) {
        UUID appointment = anAppointment(status);
        assertThat(activeQuota()).isEqualTo(1);

        cancelAppointment.cancel(appointment, patient);

        assertThat(activeQuota()).isZero();
        // The partial unique index rejects a second active appointment for the same professional and start.
        UUID replacement = insertAppointment(UUID.randomUUID(), "PENDING");
        assertThat(state(replacement)).isEqualTo("PENDING null");
    }

    @Test
    void repeatingTheCommandDoesNotCancelTwice() {
        UUID appointment = anAppointment("CONFIRMED");
        cancelAppointment.cancel(appointment, patient);

        assertThatThrownBy(() -> cancelAppointment.cancel(appointment, patient))
                .isInstanceOf(AppointmentNotActiveException.class);

        assertThat(state(appointment)).isEqualTo("CANCELLED PATIENT_REQUEST");
        assertThat(events(appointment)).isEqualTo(1);
    }

    @Test
    void twoCommandsAtTheSameTimeCancelOnce() throws Exception {
        UUID appointment = anAppointment("CONFIRMED");
        CountDownLatch ready = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            List<CompletableFuture<Throwable>> attempts = List.of(
                    attempt(pool, ready, appointment), attempt(pool, ready, appointment));
            ready.countDown();
            List<Throwable> results = attempts.stream().map(CompletableFuture::join).toList();

            assertThat(results).filteredOn(result -> result == null).hasSize(1);
            assertThat(results).filteredOn(result -> result != null)
                    .singleElement()
                    .isInstanceOf(AppointmentNotActiveException.class);
        } finally {
            pool.shutdown();
            assertThat(pool.awaitTermination(30, TimeUnit.SECONDS)).isTrue();
        }

        assertThat(state(appointment)).isEqualTo("CANCELLED PATIENT_REQUEST");
        assertThat(events(appointment)).isEqualTo(1);
    }

    /** Cancels once both workers are ready; gives null on success or the failure. */
    private CompletableFuture<Throwable> attempt(ExecutorService pool, CountDownLatch ready, UUID appointment) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                ready.await();
                cancelAppointment.cancel(appointment, patient);
                return null;
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                return interrupted;
            } catch (RuntimeException failure) {
                return failure;
            }
        }, pool);
    }

    /** An appointment of the patient at START; a pending one also has its open payment hold. */
    private UUID anAppointment(String status) {
        UUID appointment = insertAppointment(patient, status);
        if (status.equals("PENDING")) {
            jdbc.sql("""
                    INSERT INTO payment.payments (id, appointment_id, amount_minor, currency, status, expires_at)
                    VALUES (:id, :appointmentId, 500, 'USD', 'PENDING', :expiresAt)
                    """)
                    .param("id", UUID.randomUUID())
                    .param("appointmentId", appointment)
                    .param("expiresAt", CLOCK.instant().plus(Duration.ofMinutes(30)).atOffset(ZoneOffset.UTC))
                    .update();
        }
        return appointment;
    }

    private UUID insertAppointment(UUID owner, String status) {
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO scheduling.appointments
                    (id, patient_id, professional_id, care_unit_id, start_time, end_time, status, billing_mode)
                VALUES (:id, :patientId, :professionalId, :careUnitId, :start, :end, :status,
                        'SANDBOX_PAYMENT_REQUIRED')
                """)
                .param("id", id)
                .param("patientId", owner)
                .param("professionalId", professional)
                .param("careUnitId", careUnit)
                .param("start", START.atOffset(ZoneOffset.UTC))
                .param("end", START.plus(Duration.ofMinutes(15)).atOffset(ZoneOffset.UTC))
                .param("status", status)
                .update();
        return id;
    }

    private String state(UUID appointment) {
        return jdbc.sql("SELECT status, cancellation_reason FROM scheduling.appointments WHERE id = :id")
                .param("id", appointment)
                .query((rs, rowNum) -> rs.getString("status") + " " + rs.getString("cancellation_reason"))
                .single();
    }

    private long events(UUID appointment) {
        return jdbc.sql("SELECT count(*) FROM scheduling.appointment_events WHERE appointment_id = :id")
                .param("id", appointment)
                .query(Long.class)
                .single();
    }

    private int activeQuota() {
        LocalDate day = START.atZone(ZoneId.of("America/Guayaquil")).toLocalDate();
        return new TransactionTemplate(transactionManager)
                .execute(status -> patientQuota.lockAndRead(patient, careUnit, day, null))
                .activeTotal();
    }

    /** A clock the tests move to check the deadline; every other bean keeps reading it as usual. */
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
