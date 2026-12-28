package ec.edu.uce.hospitaldia.scheduling.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ListPersonalAppointmentsTests {

    private static final UUID PATIENT_ID = UUID.randomUUID();

    private final PersonalAppointmentsReader appointments = mock(PersonalAppointmentsReader.class);
    private final PatientIdentityQuery identities = mock(PatientIdentityQuery.class);
    private final ListPersonalAppointments listPersonalAppointments =
            new ListPersonalAppointments(appointments, identities);

    @Test
    void returnsThePageOfTheSignedInPatient() {
        AppointmentHistoryPage page = new AppointmentHistoryPage(List.of(), 1, 5, 7);
        when(identities.patientIdOf("patient-sub")).thenReturn(Optional.of(PATIENT_ID));
        when(appointments.historyOf(PATIENT_ID, 1, 5)).thenReturn(page);

        assertThat(listPersonalAppointments.historyOf("patient-sub", 1, 5)).isEqualTo(page);
    }

    @Test
    void aUserWithoutALocalProfileGetsAnEmptyPage() {
        AppointmentHistoryPage page = listPersonalAppointments.historyOf("unknown-sub", 0, 10);

        assertThat(page.items()).isEmpty();
        assertThat(page.totalItems()).isZero();
        verify(appointments, never()).historyOf(any(), anyInt(), anyInt());
    }

    @ParameterizedTest
    @CsvSource({"-1, 10", "0, 0", "0, 51"})
    void rejectsAPageOutsideTheAllowedRange(int page, int size) {
        assertThatThrownBy(() -> listPersonalAppointments.historyOf("patient-sub", page, size))
                .isInstanceOf(InvalidPageRequestException.class);
        verify(appointments, never()).historyOf(any(), anyInt(), anyInt());
    }

    @Test
    void acceptsTheLargestPageSize() {
        AppointmentHistoryPage page = new AppointmentHistoryPage(List.of(), 0, 50, 0);
        when(identities.patientIdOf("patient-sub")).thenReturn(Optional.of(PATIENT_ID));
        when(appointments.historyOf(PATIENT_ID, 0, 50)).thenReturn(page);

        assertThat(listPersonalAppointments.historyOf("patient-sub", 0, 50)).isEqualTo(page);
    }
}
