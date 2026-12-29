package ec.edu.uce.hospitaldia.scheduling.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentAttendanceRecorded;
import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentNotConfirmedException;
import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentStatus;
import ec.edu.uce.hospitaldia.scheduling.domain.AttendanceNotAllowedException;
import ec.edu.uce.hospitaldia.scheduling.domain.AttendanceOutcome;
import ec.edu.uce.hospitaldia.scheduling.domain.AttendanceTooEarlyException;
import ec.edu.uce.hospitaldia.scheduling.domain.BillingMode;
import ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InOrder;

class RecordAttendanceTests {

    private static final UUID APPOINTMENT = UUID.randomUUID();
    private static final UUID PATIENT = UUID.randomUUID();
    private static final UUID CARE_UNIT = UUID.randomUUID();
    private static final UUID PROFESSIONAL = UUID.randomUUID();
    private static final UUID PROFESSIONAL_USER = UUID.randomUUID();
    private static final String SUBJECT = "kc-andrea";
    private static final Instant START = Instant.parse("2027-03-01T14:00:00Z");
    // After the end of the 14:00 appointment, so both results are allowed by time.
    private static final Instant NOW = Instant.parse("2027-03-01T14:20:00Z");

    private final AppointmentRepository appointments = mock(AppointmentRepository.class);
    private final PersonalAppointmentsReader reader = mock(PersonalAppointmentsReader.class);
    private final PatientIdentityQuery identities = mock(PatientIdentityQuery.class);
    private final ProfessionalUserQuery professionalUsers = mock(ProfessionalUserQuery.class);
    private final AppointmentEvents events = mock(AppointmentEvents.class);

    private final RecordAttendance recordAttendance = new RecordAttendance(
            appointments, reader, identities, professionalUsers, events, Clock.fixed(NOW, ZoneOffset.UTC));

    @BeforeEach
    void theSignedInUserIsTheAssignedProfessional() {
        when(identities.patientIdOf(SUBJECT)).thenReturn(Optional.of(PROFESSIONAL_USER));
        when(professionalUsers.professionalIdOf(PROFESSIONAL_USER)).thenReturn(Optional.of(PROFESSIONAL));
    }

    @ParameterizedTest
    @EnumSource(AttendanceOutcome.class)
    void theResultIsSavedWithItsEventAndTheNewStatusIsReturned(AttendanceOutcome outcome) {
        lockedAs(AppointmentStatus.CONFIRMED, START);
        when(reader.findById(APPOINTMENT)).thenReturn(Optional.of(stored(outcome.status())));

        AppointmentSummary result = recordAttendance.record(APPOINTMENT, SUBJECT, outcome);

        assertThat(result.status()).isEqualTo(outcome.status());
        InOrder order = inOrder(appointments, events);
        order.verify(appointments).lockForChange(APPOINTMENT);
        order.verify(appointments).markAttendance(APPOINTMENT, outcome);
        // The actor is the professional's user and the time comes from the backend clock.
        order.verify(events).record(new AppointmentAttendanceRecorded(APPOINTMENT, PROFESSIONAL_USER, outcome, NOW));
    }

    @Test
    void anAppointmentThatIsNotConfirmedChangesNothing() {
        lockedAs(AppointmentStatus.PENDING, START);

        assertThatThrownBy(() -> recordAttendance.record(APPOINTMENT, SUBJECT, AttendanceOutcome.ATTENDED))
                .isInstanceOf(AppointmentNotConfirmedException.class);

        assertNothingChanged();
    }

    @Test
    void theRuleIsCheckedWithTheBackendClock() {
        // The 14:30 appointment has not started at 14:20.
        lockedAs(AppointmentStatus.CONFIRMED, START.plusSeconds(30 * 60));

        assertThatThrownBy(() -> recordAttendance.record(APPOINTMENT, SUBJECT, AttendanceOutcome.ATTENDED))
                .isInstanceOf(AttendanceTooEarlyException.class);

        assertNothingChanged();
    }

    @Test
    void anotherProfessionalIsNotAllowed() {
        lockedAs(AppointmentStatus.CONFIRMED, START);
        when(professionalUsers.professionalIdOf(PROFESSIONAL_USER)).thenReturn(Optional.of(UUID.randomUUID()));

        assertThatThrownBy(() -> recordAttendance.record(APPOINTMENT, SUBJECT, AttendanceOutcome.ATTENDED))
                .isInstanceOf(AttendanceNotAllowedException.class);

        assertNothingChanged();
    }

    @Test
    void aUserWhoIsNotAProfessionalGetsTheSameAnswer() {
        lockedAs(AppointmentStatus.CONFIRMED, START);
        when(professionalUsers.professionalIdOf(PROFESSIONAL_USER)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> recordAttendance.record(APPOINTMENT, SUBJECT, AttendanceOutcome.ATTENDED))
                .isInstanceOf(AttendanceNotAllowedException.class);

        assertNothingChanged();
    }

    @Test
    void aUserWithoutAProfileGetsTheSameAnswer() {
        lockedAs(AppointmentStatus.CONFIRMED, START);
        when(identities.patientIdOf(SUBJECT)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> recordAttendance.record(APPOINTMENT, SUBJECT, AttendanceOutcome.ATTENDED))
                .isInstanceOf(AttendanceNotAllowedException.class);

        assertNothingChanged();
    }

    @Test
    void anUnknownAppointmentIsNotFound() {
        when(appointments.lockForChange(APPOINTMENT)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> recordAttendance.record(APPOINTMENT, SUBJECT, AttendanceOutcome.ATTENDED))
                .isInstanceOf(ResourceNotFoundException.class);

        assertNothingChanged();
    }

    private void lockedAs(AppointmentStatus status, Instant start) {
        when(appointments.lockForChange(APPOINTMENT))
                .thenReturn(Optional.of(new LockedAppointment(PATIENT, PROFESSIONAL, CARE_UNIT, status, start)));
    }

    private static StoredAppointment stored(AppointmentStatus status) {
        return new StoredAppointment(PATIENT, new AppointmentSummary(
                APPOINTMENT, PROFESSIONAL, CARE_UNIT, START, START.plusSeconds(15 * 60), status,
                BillingMode.FREE_STUDENT, null));
    }

    private void assertNothingChanged() {
        verify(appointments, never()).markAttendance(any(), any());
        verifyNoInteractions(events);
    }
}
