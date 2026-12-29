package ec.edu.uce.hospitaldia.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import ec.edu.uce.hospitaldia.backend.BackendApplication;
import ec.edu.uce.hospitaldia.payment.application.CheckoutGateway;
import ec.edu.uce.hospitaldia.payment.application.CheckoutGateway.GatewaySession;
import ec.edu.uce.hospitaldia.payment.application.PaymentGatewayException;
import ec.edu.uce.hospitaldia.payment.application.PendingPayment;
import ec.edu.uce.hospitaldia.shared.security.Role;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * DP-232: books a paid appointment and opens its checkout through the HTTP endpoints, with every real
 * adapter on PostgreSQL 15. Only the clock and the payment provider are replaced.
 */
@SpringBootTest(classes = BackendApplication.class, properties = "spring.flyway.enabled=true")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(CheckoutIntegrationTests.FixedClock.class)
@DirtiesContext
@Testcontainers
class CheckoutIntegrationTests {

    /** Monday 07:00 in Guayaquil. */
    private static final Instant NOW = Instant.parse("2027-03-01T12:00:00Z");
    private static final String PATIENT = "kc-patient-1";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:15-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcClient jdbc;

    @MockitoBean
    private CheckoutGateway gateway;

    private final UUID careUnit = UUID.randomUUID();
    private final UUID professional = UUID.randomUUID();

    @BeforeEach
    void setUpCatalogAndGateway() {
        jdbc.sql("""
                TRUNCATE scheduling.appointments, payment.payments, identity.users, identity.student_roster,
                    catalog.working_schedules, catalog.professionals, catalog.care_units
                """).update();
        jdbc.sql("""
                INSERT INTO catalog.care_units (id, name, type, demo_tariff_minor, demo_tariff_currency)
                VALUES (?, 'Medicina General', 'CONSULTATION', 1500, 'USD')
                """).param(careUnit).update();
        jdbc.sql("""
                INSERT INTO catalog.professionals (id, user_id, care_unit_id, display_name)
                VALUES (?, ?, ?, 'Dra. Ana Torres')
                """).params(professional, UUID.randomUUID(), careUnit).update();
        jdbc.sql("""
                INSERT INTO catalog.working_schedules (id, professional_id, day_of_week, start_time, end_time, active)
                VALUES (?, ?, 1, '08:00', '12:00', TRUE)
                """).params(UUID.randomUUID(), professional).update();
        when(gateway.openSession(any())).thenAnswer(call -> {
            UUID payment = call.getArgument(0, PendingPayment.class).id();
            return new GatewaySession("cs_test_" + payment, "https://checkout.example/" + payment);
        });
    }

    @Test
    void theCheckoutUsesTheBookedPriceAndSavesTheSessionOnce() throws Exception {
        UUID appointment = bookPaidAppointment();
        UUID payment = jdbc.sql("SELECT id FROM payment.payments").query(UUID.class).single();
        jdbc.sql("UPDATE catalog.care_units SET demo_tariff_minor = 9900").update();

        for (int request = 0; request < 2; request++) {
            checkout(appointment, PATIENT)
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.paymentId").value(payment.toString()))
                    .andExpect(jsonPath("$.checkoutUrl").value("https://checkout.example/" + payment))
                    .andExpect(jsonPath("$.holdExpiresAt").value("2027-03-01T12:30:00Z"));
        }

        verify(gateway, times(2)).openSession(
                new PendingPayment(payment, appointment, 1500, "USD", Instant.parse("2027-03-01T12:30:00Z")));
        assertThat(savedPayments()).isEqualTo("cs_test_" + payment + " PENDING 1500");
    }

    @Test
    void anotherPatientCannotTellThatTheAppointmentExists() throws Exception {
        UUID appointment = bookPaidAppointment();
        signIn("kc-patient-2");

        checkout(appointment, "kc-patient-2")
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("NOT_FOUND"));
        checkout(UUID.randomUUID(), "kc-patient-2")
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("NOT_FOUND"));

        verifyNoInteractions(gateway);
    }

    @Test
    void aCancelledAppointmentAndAnExpiredHoldAreRejected() throws Exception {
        UUID appointment = bookPaidAppointment();
        jdbc.sql("UPDATE payment.payments SET expires_at = ?").param(NOW.atOffset(ZoneOffset.UTC)).update();
        checkout(appointment, PATIENT)
                .andExpect(status().is(422)).andExpect(jsonPath("$.code").value("PAYMENT_HOLD_EXPIRED"));

        jdbc.sql("UPDATE scheduling.appointments SET status = 'CANCELLED'").update();
        checkout(appointment, PATIENT)
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CHECKOUT_NOT_ALLOWED"));

        verifyNoInteractions(gateway);
    }

    @Test
    void aStudentWithTheExemptionHasNothingToPay() throws Exception {
        jdbc.sql("INSERT INTO identity.student_roster (email, active) VALUES (?, TRUE)")
                .param(PATIENT + "@uce-demo.test").update();
        UUID appointment = book("CONFIRMED");

        checkout(appointment, PATIENT)
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CHECKOUT_NOT_ALLOWED"));

        verifyNoInteractions(gateway);
        assertThat(jdbc.sql("SELECT count(*) FROM payment.payments").query(Long.class).single()).isZero();
    }

    @Test
    void aGatewayErrorLeavesThePaymentWithoutASession() throws Exception {
        UUID appointment = bookPaidAppointment();
        doThrow(new PaymentGatewayException()).when(gateway).openSession(any());

        checkout(appointment, PATIENT)
                .andExpect(status().isBadGateway()).andExpect(jsonPath("$.code").value("PAYMENT_GATEWAY_ERROR"));

        assertThat(savedPayments()).isEqualTo("none PENDING 1500");
    }

    @Test
    void aPaymentClosedDuringTheGatewayCallKeepsNoSession() throws Exception {
        UUID appointment = bookPaidAppointment();
        doAnswer(call -> {
            jdbc.sql("UPDATE payment.payments SET status = 'EXPIRED'").update();
            return new GatewaySession("cs_test_late", "https://checkout.example/late");
        }).when(gateway).openSession(any());

        checkout(appointment, PATIENT)
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CHECKOUT_NOT_ALLOWED"));

        assertThat(savedPayments()).isEqualTo("none EXPIRED 1500");
    }

    private String savedPayments() {
        return jdbc.sql("""
                SELECT coalesce(checkout_session_id, 'none') || ' ' || status || ' ' || amount_minor
                FROM payment.payments
                """).query(String.class).single();
    }

    private UUID bookPaidAppointment() throws Exception {
        return book("PENDING");
    }

    private UUID book(String expectedStatus) throws Exception {
        signIn(PATIENT);
        String booked = mockMvc.perform(post("/api/v1/appointments")
                        .with(patient(PATIENT))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"professionalId": "%s", "careUnitId": "%s", "slotStart": "2027-03-01T14:00:00Z"}
                                """.formatted(professional, careUnit)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value(expectedStatus))
                .andReturn().getResponse().getContentAsString();
        return UUID.fromString(JsonPath.read(booked, "$.appointmentId"));
    }

    private void signIn(String subject) throws Exception {
        mockMvc.perform(get("/api/v1/auth/me").with(patient(subject))).andExpect(status().isOk());
    }

    private ResultActions checkout(UUID appointment, String subject) throws Exception {
        return mockMvc.perform(post("/api/v1/payments/checkout")
                .with(patient(subject))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"appointmentId\": \"" + appointment + "\"}"));
    }

    private static RequestPostProcessor patient(String subject) {
        return jwt()
                .jwt(token -> token.subject(subject)
                        .claim("email", subject + "@uce-demo.test").claim("email_verified", true))
                .authorities(new SimpleGrantedAuthority(Role.PATIENT.authority()));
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
