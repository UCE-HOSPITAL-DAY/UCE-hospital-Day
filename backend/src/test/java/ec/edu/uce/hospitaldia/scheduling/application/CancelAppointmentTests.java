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
import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentStatus;
import ec.edu.uce.hospitaldia.scheduling.domain.CancellationDeadlinePassedException;
import ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

class CancelAppointmentTests {

    private static final UUID APPOINTMENT = UUID.randomUUID();
    private static final UUID PATIENT = UUID.randomUUID();
    private static final Instant NOW = Instant.parse("2027-03-01T12:00:00Z");
    private static final Instant START = Instant.parse("2027-03-01T14:00:00Z");

    private final AppointmentRepository appointments = mock(AppointmentRepository.class);
    private final PaymentHoldCloser paymentHolds = mock(PaymentHoldCloser.class);
    private final AppointmentEvents events = mock(AppointmentEvents.class);

    private final CancelAppointment cancelAppointment =
            new CancelAppointment(appointments, paymentHolds, events, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void aConfirmedAppointmentIsCancelledAndItsEventRecorded() {
        lockedAs(AppointmentStatus.CONFIRMED, START);

        cancelAppointment.cancel(APPOINTMENT, PATIENT);

        InOrder order = inOrder(appointments, events);
        order.verify(appointments).lockForChange(APPOINTMENT);
        order.verify(appointments).markCancelled(APPOINTMENT, CancelAppointment.PATIENT_REQUEST);
        order.verify(events).record(
                new AppointmentCancelled(APPOINTMENT, PATIENT, CancelAppointment.PATIENT_REQUEST, NOW));
        verifyNoInteractions(paymentHolds);
    }

    @Test
    void aPendingAppointmentAlsoClosesItsPaymentHold() {
        lockedAs(AppointmentStatus.PENDING, START);

        cancelAppointment.cancel(APPOINTMENT, PATIENT);

        verify(appointments).markCancelled(APPOINTMENT, CancelAppointment.PATIENT_REQUEST);
        verify(paymentHolds).close(APPOINTMENT);
    }

    @Test
    void aRejectedCancellationChangesNothing() {
        // 29 minutes before the start, checked on the locked state.
        lockedAs(AppointmentStatus.CONFIRMED, NOW.plusSeconds(29 * 60));

        assertThatThrownBy(() -> cancelAppointment.cancel(APPOINTMENT, PATIENT))
                .isInstanceOf(CancellationDeadlinePassedException.class);

        verify(appointments, never()).markCancelled(any(), any());
        verifyNoInteractions(paymentHolds, events);
    }

    @Test
    void anUnknownAppointmentIsNotFound() {
        when(appointments.lockForChange(APPOINTMENT)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cancelAppointment.cancel(APPOINTMENT, PATIENT))
                .isInstanceOf(ResourceNotFoundException.class);

        verifyNoInteractions(paymentHolds, events);
    }

    private void lockedAs(AppointmentStatus status, Instant start) {
        when(appointments.lockForChange(APPOINTMENT))
                .thenReturn(Optional.of(
                        new LockedAppointment(PATIENT, UUID.randomUUID(), UUID.randomUUID(), status, start)));
    }
}
