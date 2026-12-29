package ec.edu.uce.hospitaldia.scheduling.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentConfirmed;
import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentStatus;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class ConfirmPaidAppointmentTests {

    private static final UUID APPOINTMENT = UUID.randomUUID();
    private static final UUID PATIENT = UUID.randomUUID();
    private static final Instant NOW = Instant.parse("2027-03-01T12:00:00Z");

    private final AppointmentRepository appointments = mock(AppointmentRepository.class);
    private final AppointmentEvents events = mock(AppointmentEvents.class);
    private final ConfirmPaidAppointment confirmPaidAppointment =
            new ConfirmPaidAppointment(appointments, events, Clock.fixed(NOW, ZoneOffset.UTC));

    @ParameterizedTest
    @EnumSource(AppointmentStatus.class)
    void onlyAPendingAppointmentCanBeConfirmed(AppointmentStatus status) {
        when(appointments.lockForChange(APPOINTMENT)).thenReturn(Optional.of(
                new LockedAppointment(PATIENT, UUID.randomUUID(), UUID.randomUUID(), status, NOW)));

        assertThat(confirmPaidAppointment.lockPending(APPOINTMENT)).isEqualTo(status == AppointmentStatus.PENDING);
    }

    @Test
    void aMissingAppointmentCannotBeConfirmed() {
        when(appointments.lockForChange(APPOINTMENT)).thenReturn(Optional.empty());

        assertThat(confirmPaidAppointment.lockPending(APPOINTMENT)).isFalse();
    }

    @Test
    void theConfirmationIsRecordedWithThePatientWhoPaid() {
        when(appointments.markConfirmed(APPOINTMENT)).thenReturn(Optional.of(PATIENT));

        confirmPaidAppointment.confirm(APPOINTMENT);

        verify(events).record(new AppointmentConfirmed(APPOINTMENT, PATIENT, "PAYMENT_SUCCEEDED", NOW));
    }

    @Test
    void anAppointmentThatIsNotPendingLeavesNoEvent() {
        when(appointments.markConfirmed(APPOINTMENT)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> confirmPaidAppointment.confirm(APPOINTMENT))
                .isInstanceOf(IllegalStateException.class);

        verifyNoInteractions(events);
    }
}
