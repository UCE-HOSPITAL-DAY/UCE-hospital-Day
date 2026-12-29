package ec.edu.uce.hospitaldia.scheduling.application;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentRescheduled;
import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentStatus;
import ec.edu.uce.hospitaldia.scheduling.domain.PatientQuota;
import ec.edu.uce.hospitaldia.scheduling.domain.RescheduleDeadlinePassedException;
import ec.edu.uce.hospitaldia.scheduling.domain.TimeSlot;
import ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

class RescheduleAppointmentTests {

    private static final UUID APPOINTMENT = UUID.randomUUID();
    private static final UUID PATIENT = UUID.randomUUID();
    private static final UUID PROFESSIONAL = UUID.randomUUID();
    private static final UUID UNIT = UUID.randomUUID();
    /** Monday 07:00 in Guayaquil. */
    private static final Instant NOW = Instant.parse("2027-03-01T12:00:00Z");
    private static final Instant ORIGINAL = Instant.parse("2027-03-01T14:00:00Z");
    private static final Instant NEW_START = Instant.parse("2027-03-01T15:00:00Z");
    private static final TimeSlot NEW_SLOT = TimeSlot.startingAt(NEW_START);
    private static final LocalDate MONDAY = LocalDate.of(2027, 3, 1);

    private final AppointmentRepository appointments = mock(AppointmentRepository.class);
    private final PatientQuotaLock quotaLock = mock(PatientQuotaLock.class);
    private final ClosedDayLock closedDayLock = mock(ClosedDayLock.class);
    private final ProfessionalAssignmentQuery assignments = mock(ProfessionalAssignmentQuery.class);
    private final ListAvailableSlots availableSlots = mock(ListAvailableSlots.class);
    private final AppointmentEvents events = mock(AppointmentEvents.class);

    private final RescheduleAppointment rescheduleAppointment = new RescheduleAppointment(
            appointments, quotaLock, closedDayLock, assignments, availableSlots, events,
            Clock.fixed(NOW, ZoneOffset.UTC));

    @BeforeEach
    void aConfirmedAppointmentAndAFreeNewSlot() {
        lockedAs(AppointmentStatus.CONFIRMED, ORIGINAL);
        when(quotaLock.lockAndRead(PATIENT, UNIT, MONDAY, APPOINTMENT)).thenReturn(new PatientQuota(1, 0));
        when(assignments.isActiveIn(PROFESSIONAL, UNIT)).thenReturn(true);
        when(availableSlots.forProfessional(PROFESSIONAL)).thenReturn(List.of(NEW_SLOT));
        when(appointments.reschedule(APPOINTMENT, NEW_SLOT)).thenReturn(1L);
    }

    @Test
    void theAppointmentMovesAfterTheLocksAndChecksAndItsEventIsRecorded() {
        rescheduleAppointment.reschedule(APPOINTMENT, PATIENT, NEW_START);

        InOrder order = inOrder(appointments, quotaLock, closedDayLock, availableSlots, events);
        order.verify(appointments).lockForChange(APPOINTMENT);
        order.verify(quotaLock).lockAndRead(PATIENT, UNIT, MONDAY, APPOINTMENT);
        order.verify(closedDayLock).lockForBooking(MONDAY);
        order.verify(availableSlots).forProfessional(PROFESSIONAL);
        order.verify(appointments).reschedule(APPOINTMENT, NEW_SLOT);
        order.verify(events).record(new AppointmentRescheduled(APPOINTMENT, PATIENT, 1L, NOW));
    }

    @Test
    void aBrokenRuleLeavesTheOriginalReservationUntouched() {
        // 29 minutes before the original start, checked on the locked state.
        lockedAs(AppointmentStatus.CONFIRMED, NOW.plusSeconds(29 * 60));

        assertThatThrownBy(() -> rescheduleAppointment.reschedule(APPOINTMENT, PATIENT, NEW_START))
                .isInstanceOf(RescheduleDeadlinePassedException.class);

        verify(appointments, never()).reschedule(any(), any());
        verifyNoInteractions(closedDayLock, events);
    }

    @Test
    void aNewSlotThatIsNotFreeLeavesTheOriginalReservationUntouched() {
        when(availableSlots.forProfessional(PROFESSIONAL)).thenReturn(List.of());

        assertThatThrownBy(() -> rescheduleAppointment.reschedule(APPOINTMENT, PATIENT, NEW_START))
                .isInstanceOf(SlotUnavailableException.class);

        verify(appointments, never()).reschedule(any(), any());
        verifyNoInteractions(events);
    }

    @Test
    void aProfessionalNoLongerInTheUnitLeavesTheOriginalReservationUntouched() {
        when(assignments.isActiveIn(PROFESSIONAL, UNIT)).thenReturn(false);

        assertThatThrownBy(() -> rescheduleAppointment.reschedule(APPOINTMENT, PATIENT, NEW_START))
                .isInstanceOf(ProfessionalNotInCareUnitException.class);

        verify(appointments, never()).reschedule(any(), any());
        verifyNoInteractions(events);
    }

    @Test
    void anUnknownAppointmentIsNotFound() {
        when(appointments.lockForChange(APPOINTMENT)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> rescheduleAppointment.reschedule(APPOINTMENT, PATIENT, NEW_START))
                .isInstanceOf(ResourceNotFoundException.class);

        verifyNoInteractions(quotaLock, closedDayLock, events);
    }

    private void lockedAs(AppointmentStatus status, Instant start) {
        when(appointments.lockForChange(APPOINTMENT))
                .thenReturn(Optional.of(new LockedAppointment(PATIENT, PROFESSIONAL, UNIT, status, start)));
    }
}
