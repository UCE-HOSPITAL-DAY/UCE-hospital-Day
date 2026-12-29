package ec.edu.uce.hospitaldia.backend.integration;

import static java.util.concurrent.TimeUnit.MILLISECONDS;
import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import ec.edu.uce.hospitaldia.scheduling.application.AppointmentEvents;
import ec.edu.uce.hospitaldia.scheduling.application.ExpireUnpaidHold;
import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentConfirmed;
import ec.edu.uce.hospitaldia.shared.webhook.HmacSha256SignatureVerifier;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.locks.LockSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * DP-236: sends signed Stripe events to the webhook with every real adapter on PostgreSQL 15. Only the
 * clock of the hold is fixed; the signatures use the real time. In the races, {@code pg_locks} shows when
 * a transaction is really waiting, so the order does not depend on timing.
 */
@SpringBootTest(
        classes = BackendApplication.class,
        properties = {"spring.flyway.enabled=true", "stripe.webhook-secret=whsec_test"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ConfirmPaidAppointmentIntegrationTests.FixedClock.class)
@DirtiesContext
@Testcontainers
@ExtendWith(OutputCaptureExtension.class)
class ConfirmPaidAppointmentIntegrationTests {

    private static final Instant NOW = Instant.parse("2027-03-01T12:00:00Z");
    private static final Instant START = Instant.parse("2027-03-01T14:00:00Z");
    private static final String COMPLETED = "checkout.session.completed";
    private static final String SESSION = "cs_test_1";
    private static final String PENDING = "PENDING null / PENDING";
    private static final String CONFIRMED = "CONFIRMED null / SUCCEEDED";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:15-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private ExpireUnpaidHold expireUnpaidHold;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @MockitoSpyBean
    private AppointmentEvents events;

    private final UUID patient = UUID.randomUUID();
    private final UUID appointment = UUID.randomUUID();
    private final UUID payment = UUID.randomUUID();

    @BeforeEach
    void aPendingAppointmentWithItsCheckout() {
        jdbc.sql("""
                TRUNCATE scheduling.appointments, scheduling.appointment_events, payment.payments,
                    payment.webhook_events
                """).update();
        jdbc.sql("""
                INSERT INTO scheduling.appointments
                    (id, patient_id, professional_id, care_unit_id, start_time, end_time, status, billing_mode)
                VALUES (?, ?, ?, ?, ?, ?, 'PENDING', 'SANDBOX_PAYMENT_REQUIRED')
                """)
                .params(appointment, patient, UUID.randomUUID(), UUID.randomUUID(), START.atOffset(ZoneOffset.UTC),
                        START.plus(Duration.ofMinutes(15)).atOffset(ZoneOffset.UTC))
                .update();
        jdbc.sql("""
                INSERT INTO payment.payments
                    (id, appointment_id, checkout_session_id, amount_minor, currency, status, expires_at)
                VALUES (?, ?, ?, 1500, 'USD', 'PENDING', ?)
                """)
                .params(payment, appointment, SESSION, NOW.plusSeconds(1).atOffset(ZoneOffset.UTC))
                .update();
    }

    @Test
    void aPaymentInTimeConfirmsTheAppointmentAndRecordsItsEvent() throws Exception {
        assertThat(send("evt_1", COMPLETED, paidSession())).isEqualTo(200);

        assertThat(state()).isEqualTo(CONFIRMED);
        assertThat(appointmentEvents())
                .containsExactly(appointment + " APPOINTMENT_CONFIRMED " + patient + " PAYMENT_SUCCEEDED");
        assertThat(webhookEvents()).containsExactly("stripe:evt_1");
    }

    @Test
    void aRepeatedEventAndAnotherEventOfTheSamePaymentChangeNothingMore(CapturedOutput output) throws Exception {
        for (String eventId : List.of("evt_1", "evt_1", "evt_2")) {
            assertThat(send(eventId, COMPLETED, paidSession())).isEqualTo(200);
        }

        assertThat(state()).isEqualTo(CONFIRMED);
        assertThat(appointmentEvents()).hasSize(1);
        assertThat(webhookEvents()).containsExactly("stripe:evt_1", "stripe:evt_2");
        assertThat(output).doesNotContain("Paid checkout not applied");
    }

    @Test
    void aPaymentAfterTheExpirationReactivatesNothing(CapturedOutput output) throws Exception {
        assertThat(expireUnpaidHold.expire(appointment)).isTrue();

        assertThat(send("evt_1", COMPLETED, paidSession())).isEqualTo(200);

        assertNotApplied("CANCELLED PAYMENT_EXPIRED / EXPIRED", output);
    }

    @Test
    void aPaymentWhenTheHoldEndsIsLateEvenBeforeTheExpirationJobRuns(CapturedOutput output) throws Exception {
        jdbc.sql("UPDATE payment.payments SET expires_at = ?").param(NOW.atOffset(ZoneOffset.UTC)).update();

        assertThat(send("evt_1", COMPLETED, paidSession())).isEqualTo(200);

        assertNotApplied(PENDING, output);
    }

    @ParameterizedTest
    @CsvSource({
        "cs_test_1, cs_test_2",
        "1500, 1499",
        "usd, eur",
        "paymentId, other",
        "appointmentId, other"
    })
    void aPaymentThatDoesNotMatchTheBookingIsNotApplied(String original, String changed, CapturedOutput output)
            throws Exception {
        assertThat(send("evt_1", COMPLETED, paidSession().replace(original, changed))).isEqualTo(200);

        assertNotApplied(PENDING, output);
    }

    @Test
    void aPaymentOfAnotherAppointmentOrAnUnknownPaymentIsNotApplied(CapturedOutput output) throws Exception {
        String other = UUID.randomUUID().toString();

        assertThat(send("evt_1", COMPLETED, paidSession().replace(appointment.toString(), other))).isEqualTo(200);
        assertNotApplied(PENDING, output);

        assertThat(send("evt_2", COMPLETED, paidSession().replace(payment.toString(), other))).isEqualTo(200);
        assertThat(state()).isEqualTo(PENDING);
    }

    @ParameterizedTest
    @ValueSource(strings = {"checkout.session.expired", "payment_intent.succeeded", "checkout.session.completed"})
    void otherEventsAndUnpaidCheckoutsOnlyStayRecorded(String type, CapturedOutput output) throws Exception {
        String session = type.equals(COMPLETED) ? paidSession().replace("\"paid\"", "\"unpaid\"") : paidSession();

        assertThat(send("evt_1", type, session)).isEqualTo(200);

        assertThat(state()).isEqualTo(PENDING);
        assertThat(appointmentEvents()).isEmpty();
        assertThat(webhookEvents()).containsExactly("stripe:evt_1");
        assertThat(output).doesNotContain("Paid checkout not applied");
    }

    @Test
    void aFailureRollsEverythingBackSoStripeCanRetry() throws Exception {
        doThrow(new IllegalStateException("event store down"))
                .doCallRealMethod()
                .when(events).record(any(AppointmentConfirmed.class));

        assertThat(send("evt_1", COMPLETED, paidSession())).isEqualTo(500);
        assertThat(state()).isEqualTo(PENDING);
        assertThat(webhookEvents()).isEmpty();

        assertThat(send("evt_1", COMPLETED, paidSession())).isEqualTo(200);
        assertThat(state()).isEqualTo(CONFIRMED);
    }

    @Test
    void anExpirationThatLocksFirstWinsAgainstThePayment() throws Exception {
        try (ExecutorService pool = Executors.newSingleThreadExecutor()) {
            Future<Integer> webhook = new TransactionTemplate(transactionManager).execute(status -> {
                assertThat(expireUnpaidHold.expire(appointment)).isTrue();
                Future<Integer> waiting = pool.submit(() -> send("evt_1", COMPLETED, paidSession()));
                awaitATransactionWaitingForALock();
                return waiting; // the expiration commits here, while the webhook waits
            });
            assertThat(webhook.get(60, SECONDS)).isEqualTo(200);
        }

        assertThat(state()).isEqualTo("CANCELLED PAYMENT_EXPIRED / EXPIRED");
        assertThat(appointmentEvents()).isEmpty();
    }

    @Test
    void aPaymentThatLocksFirstWinsAgainstTheExpiration() throws Exception {
        CountDownLatch confirming = new CountDownLatch(1);
        CountDownLatch expirationWaits = new CountDownLatch(1);
        doAnswer(invocation -> {
            confirming.countDown();
            assertThat(expirationWaits.await(30, SECONDS)).isTrue(); // keeps the webhook transaction open
            return invocation.callRealMethod();
        }).when(events).record(any(AppointmentConfirmed.class));

        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            Future<Integer> webhook = pool.submit(() -> send("evt_1", COMPLETED, paidSession()));
            assertThat(confirming.await(30, SECONDS)).isTrue();
            Future<Boolean> expiration = pool.submit(() -> expireUnpaidHold.expire(appointment));
            awaitATransactionWaitingForALock();
            expirationWaits.countDown();

            assertThat(webhook.get(60, SECONDS)).isEqualTo(200);
            assertThat(expiration.get(60, SECONDS)).isFalse();
        }

        assertThat(state()).isEqualTo(CONFIRMED);
        assertThat(appointmentEvents()).hasSize(1);
    }

    private void awaitATransactionWaitingForALock() {
        long deadline = System.nanoTime() + SECONDS.toNanos(30);
        while (jdbc.sql("SELECT count(*) FROM pg_locks WHERE NOT granted").query(Long.class).single() == 0) {
            if (System.nanoTime() > deadline) {
                throw new AssertionError("No transaction waited for a lock");
            }
            LockSupport.parkNanos(MILLISECONDS.toNanos(50));
        }
    }

    private void assertNotApplied(String expectedState, CapturedOutput output) {
        assertThat(state()).isEqualTo(expectedState);
        assertThat(appointmentEvents()).isEmpty();
        assertThat(webhookEvents()).containsExactly("stripe:evt_1");
        assertThat(output).containsOnlyOnce("Paid checkout not applied").doesNotContain("patient@example.test");
    }

    private String paidSession() {
        return """
                {"id": "%s", "payment_status": "paid", "amount_total": 1500, "currency": "usd",
                 "customer_details": {"email": "patient@example.test"},
                 "metadata": {"paymentId": "%s", "appointmentId": "%s"}}
                """.formatted(SESSION, payment, appointment);
    }

    /** Signs the event as Stripe does and returns the HTTP status of the webhook. */
    private int send(String eventId, String type, String session) throws Exception {
        String body = "{\"id\": \"" + eventId + "\", \"type\": \"" + type + "\", \"data\": {\"object\": "
                + session + "}}";
        long timestamp = Instant.now().getEpochSecond();
        String signature = HexFormat.of().formatHex(new HmacSha256SignatureVerifier("whsec_test", "unused")
                .sign((timestamp + "." + body).getBytes(StandardCharsets.UTF_8)));
        return mockMvc.perform(post("/api/v1/webhooks/stripe")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Stripe-Signature", "t=" + timestamp + ",v1=" + signature)
                        .content(body.getBytes(StandardCharsets.UTF_8)))
                .andReturn().getResponse().getStatus();
    }

    /** Status and cancellation reason of the appointment, and status of its payment. */
    private String state() {
        return jdbc.sql("""
                SELECT a.status || ' ' || coalesce(a.cancellation_reason, 'null') || ' / ' || p.status
                FROM scheduling.appointments a JOIN payment.payments p ON p.appointment_id = a.id
                """).query(String.class).single();
    }

    private List<String> appointmentEvents() {
        return jdbc.sql("""
                SELECT appointment_id || ' ' || event_type || ' ' || actor_id || ' ' || reason
                FROM scheduling.appointment_events
                """).query(String.class).list();
    }

    private List<String> webhookEvents() {
        return jdbc.sql("SELECT provider_event_id FROM payment.webhook_events ORDER BY provider_event_id")
                .query(String.class).list();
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
