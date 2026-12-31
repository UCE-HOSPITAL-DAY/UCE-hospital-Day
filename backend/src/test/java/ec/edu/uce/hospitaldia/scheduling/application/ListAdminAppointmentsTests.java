package ec.edu.uce.hospitaldia.scheduling.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentStatus;
import ec.edu.uce.hospitaldia.scheduling.domain.BillingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ListAdminAppointmentsTests {

    private static final AdminAppointmentFilter FILTER =
            new AdminAppointmentFilter(UUID.randomUUID(), null, LocalDate.of(2027, 3, 1), AppointmentStatus.CONFIRMED);

    private final AdminAppointmentsReader reader = mock(AdminAppointmentsReader.class);
    private final PatientContactQuery contacts = mock(PatientContactQuery.class);
    private final ListAdminAppointments listAdminAppointments = new ListAdminAppointments(reader, contacts);

    @Test
    void eachAppointmentCarriesItsPatientContactWhenTheProfileExists() {
        StoredAppointment ana = stored(UUID.randomUUID());
        StoredAppointment noProfile = stored(UUID.randomUUID());
        PatientContact anaContact = new PatientContact("Ana Torres", "ana@uce.edu.ec");
        when(reader.find(FILTER, 20, 40)).thenReturn(List.of(ana, noProfile));
        when(reader.count(FILTER)).thenReturn(42L);
        when(contacts.contactsOf(Set.of(ana.patientId(), noProfile.patientId())))
                .thenReturn(Map.of(ana.patientId(), anaContact));

        AdminAppointmentPage page = listAdminAppointments.list(FILTER, 2, 20);

        assertThat(page.items()).containsExactly(
                new AdminAppointmentView(ana.summary(), ana.patientId(), anaContact),
                new AdminAppointmentView(noProfile.summary(), noProfile.patientId(), null));
        assertThat(page.page()).isEqualTo(2);
        assertThat(page.size()).isEqualTo(20);
        assertThat(page.totalItems()).isEqualTo(42);
    }

    @ParameterizedTest
    @CsvSource({"-1, 20", "0, 0", "0, 51"})
    void anInvalidPageIsRejectedBeforeReading(int page, int size) {
        assertThatThrownBy(() -> listAdminAppointments.list(FILTER, page, size))
                .isInstanceOf(InvalidPageRequestException.class);

        verifyNoInteractions(reader, contacts);
    }

    private static StoredAppointment stored(UUID patientId) {
        Instant start = Instant.parse("2027-03-01T14:00:00Z");
        return new StoredAppointment(patientId, new AppointmentSummary(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), start, start.plusSeconds(900),
                AppointmentStatus.CONFIRMED, BillingMode.FREE_STUDENT, null));
    }
}
