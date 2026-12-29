package ec.edu.uce.hospitaldia.scheduling.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentStatus;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InOrder;

class ExpireUnpaidHoldTests {

    private static final UUID APPOINTMENT = UUID.randomUUID();
    private static final Instant START = Instant.parse("2027-03-01T14:00:00Z");

    private final AppointmentRepository appointments = mock(AppointmentRepository.class);
    private final PaymentHoldCloser paymentHolds = mock(PaymentHoldCloser.class);

    private final ExpireUnpaidHold expireUnpaidHold = new ExpireUnpaidHold(appointments, paymentHolds);

    @Test
    void aPendingAppointmentIsCancelledAndItsPaymentExpired() {
        lockedAs(AppointmentStatus.PENDING);

        assertThat(expireUnpaidHold.expire(APPOINTMENT)).isTrue();

        InOrder order = inOrder(appointments, paymentHolds);
        order.verify(appointments).lockForChange(APPOINTMENT);
        order.verify(appointments).markCancelled(APPOINTMENT, ExpireUnpaidHold.PAYMENT_EXPIRED);
        order.verify(paymentHolds).close(APPOINTMENT);
    }

    @ParameterizedTest
    @EnumSource(value = AppointmentStatus.class, names = "PENDING", mode = EnumSource.Mode.EXCLUDE)
    void anAppointmentThatIsNoLongerPendingIsLeftAsItIs(AppointmentStatus status) {
        // For example, paid in time, cancelled by the patient or already expired by another replica.
        lockedAs(status);

        assertThat(expireUnpaidHold.expire(APPOINTMENT)).isFalse();

        verify(appointments, never()).markCancelled(any(), any());
        verifyNoInteractions(paymentHolds);
    }

    @Test
    void aMissingAppointmentIsSkipped() {
        when(appointments.lockForChange(APPOINTMENT)).thenReturn(Optional.empty());

        assertThat(expireUnpaidHold.expire(APPOINTMENT)).isFalse();

        verifyNoInteractions(paymentHolds);
    }

    private void lockedAs(AppointmentStatus status) {
        when(appointments.lockForChange(APPOINTMENT)).thenReturn(Optional.of(
                new LockedAppointment(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), status, START)));
    }
}
