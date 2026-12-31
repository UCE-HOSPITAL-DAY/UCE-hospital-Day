package ec.edu.uce.hospitaldia.scheduling.application;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentCancelled;
import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentNotActiveException;
import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentStatus;
import ec.edu.uce.hospitaldia.scheduling.domain.CancellationReasonRequiredException;
import ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

class CancelAppointmentAsAdminTests {

    private static final UUID APPOINTMENT = UUID.randomUUID();
    private static final UUID ADMIN = UUID.randomUUID();
    /** Ten minutes after the start: the professional did not come. */
    private static final Instant START = Instant.parse("2027-03-01T14:00:00Z");
    private static final Instant NOW = START.plusSeconds(600);

    private final AppointmentRepository appointments = mock(AppointmentRepository.class);
    private final PaymentHoldCloser paymentHolds = mock(PaymentHoldCloser.class);
    private final PaymentRefundRequester paymentRefunds = mock(PaymentRefundRequester.class);
    private final AppointmentEvents events = mock(AppointmentEvents.class);
    private final CancelAppointmentAsAdmin cancelAsAdmin = new CancelAppointmentAsAdmin(
            appointments, paymentHolds, paymentRefunds, events, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void aConfirmedAppointmentIsCancelledAfterItsStartAndTheNoteIsRecorded() {
        lockedAs(AppointmentStatus.CONFIRMED);

        cancelAsAdmin.cancel(APPOINTMENT, ADMIN, " La profesional no asistió ");

        InOrder order = inOrder(appointments, paymentRefunds, events);
        order.verify(appointments).lockForChange(APPOINTMENT);
        order.verify(appointments).markCancelled(APPOINTMENT, CancelAppointmentAsAdmin.ADMIN_CANCELLED);
        // A confirmed appointment may have been paid: its refund is requested in the same transaction.
        order.verify(paymentRefunds).requestRefund(APPOINTMENT);
        order.verify(events).record(new AppointmentCancelled(
                APPOINTMENT, ADMIN, CancelAppointmentAsAdmin.ADMIN_CANCELLED, "La profesional no asistió", NOW));
        verifyNoInteractions(paymentHolds);
    }

    @Test
    void aPendingAppointmentAlsoClosesItsPaymentHold() {
        lockedAs(AppointmentStatus.PENDING);

        cancelAsAdmin.cancel(APPOINTMENT, ADMIN, "Emergencia");

        verify(paymentHolds).close(APPOINTMENT);
        verifyNoInteractions(paymentRefunds);
    }

    @Test
    void withoutAReasonNothingChanges() {
        lockedAs(AppointmentStatus.CONFIRMED);

        assertThatThrownBy(() -> cancelAsAdmin.cancel(APPOINTMENT, ADMIN, "  "))
                .isInstanceOf(CancellationReasonRequiredException.class);

        verify(appointments, never()).markCancelled(any(), any());
        verifyNoInteractions(paymentHolds, paymentRefunds, events);
    }

    @Test
    void anAppointmentThatIsNoLongerActiveIsLeftAsItIs() {
        lockedAs(AppointmentStatus.ATTENDED);

        assertThatThrownBy(() -> cancelAsAdmin.cancel(APPOINTMENT, ADMIN, "Motivo"))
                .isInstanceOf(AppointmentNotActiveException.class);

        verify(appointments, never()).markCancelled(any(), any());
        verifyNoInteractions(paymentRefunds, events);
    }

    @Test
    void anUnknownAppointmentIsNotFound() {
        when(appointments.lockForChange(APPOINTMENT)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cancelAsAdmin.cancel(APPOINTMENT, ADMIN, "Motivo"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    private void lockedAs(AppointmentStatus status) {
        when(appointments.lockForChange(APPOINTMENT)).thenReturn(Optional.of(
                new LockedAppointment(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), status, START)));
    }
}
