package ec.edu.uce.hospitaldia.payment.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import ec.edu.uce.hospitaldia.payment.application.CheckoutGateway.GatewaySession;
import ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CreateCheckoutSessionTests {

    private static final Instant NOW = Instant.parse("2027-03-01T12:00:00Z");
    private static final String SUBJECT = "kc-patient-1";
    private static final UUID APPOINTMENT = UUID.randomUUID();
    private static final PendingPayment PAYMENT =
            new PendingPayment(UUID.randomUUID(), APPOINTMENT, 1500, "USD", NOW.plusSeconds(1));
    private static final GatewaySession SESSION = new GatewaySession("cs_test_1", "https://checkout.example/1");

    private final PayableAppointmentQuery appointments = mock(PayableAppointmentQuery.class);
    private final PendingPayments payments = mock(PendingPayments.class);
    private final CheckoutGateway gateway = mock(CheckoutGateway.class);
    private final CreateCheckoutSession createCheckoutSession =
            new CreateCheckoutSession(appointments, payments, gateway, Clock.fixed(NOW, ZoneOffset.UTC));

    @BeforeEach
    void aHeldAppointment() {
        when(appointments.isAwaitingPayment(APPOINTMENT, SUBJECT)).thenReturn(true);
        when(payments.findByAppointment(APPOINTMENT)).thenReturn(Optional.of(PAYMENT));
        when(gateway.openSession(PAYMENT)).thenReturn(SESSION);
        when(payments.saveCheckoutSession(PAYMENT.id(), SESSION.id())).thenReturn(true);
    }

    @Test
    void opensTheSessionWithTheSavedPriceAndSavesItsId() {
        assertThat(createCheckoutSession.create(APPOINTMENT, SUBJECT))
                .isEqualTo(new CheckoutSession(PAYMENT.id(), SESSION.url(), PAYMENT.holdExpiresAt()));

        verify(gateway).openSession(PAYMENT);
        verify(payments).saveCheckoutSession(PAYMENT.id(), SESSION.id());
    }

    @Test
    void aSecondRequestUsesTheSamePaymentAndReturnsTheSameCheckout() {
        CheckoutSession first = createCheckoutSession.create(APPOINTMENT, SUBJECT);

        assertThat(createCheckoutSession.create(APPOINTMENT, SUBJECT)).isEqualTo(first);

        // The gateway is idempotent by payment; StripeCheckoutGatewayTests checks the key it sends.
        verify(gateway, times(2)).openSession(PAYMENT);
    }

    @Test
    void anUnknownAppointmentOrOneOfAnotherPatientIsNotFound() {
        when(appointments.isAwaitingPayment(APPOINTMENT, SUBJECT)).thenThrow(new ResourceNotFoundException("x"));

        assertRejectedBeforeTheGateway(ResourceNotFoundException.class);
    }

    @Test
    void anAppointmentThatIsNotAwaitingAPaymentIsRejected() {
        when(appointments.isAwaitingPayment(APPOINTMENT, SUBJECT)).thenReturn(false);

        assertRejectedBeforeTheGateway(CheckoutNotAllowedException.class);
    }

    @Test
    void anAppointmentWithoutAPendingPaymentIsRejected() {
        when(payments.findByAppointment(APPOINTMENT)).thenReturn(Optional.empty());

        assertRejectedBeforeTheGateway(CheckoutNotAllowedException.class);
    }

    @ParameterizedTest
    @ValueSource(longs = {0, 1})
    void anExpiredHoldIsRejectedFromTheExactMomentItEnds(long secondsAgo) {
        when(payments.findByAppointment(APPOINTMENT)).thenReturn(Optional.of(
                new PendingPayment(PAYMENT.id(), APPOINTMENT, 1500, "USD", NOW.minusSeconds(secondsAgo))));

        assertRejectedBeforeTheGateway(PaymentHoldExpiredException.class);
    }

    @Test
    void aGatewayErrorSavesNothing() {
        when(gateway.openSession(PAYMENT)).thenThrow(new PaymentGatewayException());

        assertThatThrownBy(() -> createCheckoutSession.create(APPOINTMENT, SUBJECT))
                .isInstanceOf(PaymentGatewayException.class);

        verify(payments, never()).saveCheckoutSession(any(), any());
    }

    @Test
    void aPaymentClosedWhileTheGatewayAnsweredDoesNotReturnTheCheckout() {
        when(payments.saveCheckoutSession(PAYMENT.id(), SESSION.id())).thenReturn(false);

        assertThatThrownBy(() -> createCheckoutSession.create(APPOINTMENT, SUBJECT))
                .isInstanceOf(CheckoutNotAllowedException.class);
    }

    private void assertRejectedBeforeTheGateway(Class<? extends RuntimeException> error) {
        assertThatThrownBy(() -> createCheckoutSession.create(APPOINTMENT, SUBJECT)).isInstanceOf(error);
        verifyNoInteractions(gateway);
        verify(payments, never()).saveCheckoutSession(any(), any());
    }
}
