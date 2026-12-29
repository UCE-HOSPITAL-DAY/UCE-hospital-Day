package ec.edu.uce.hospitaldia.scheduling.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentStatus;
import ec.edu.uce.hospitaldia.scheduling.domain.BillingMode;
import ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AppointmentPaymentQueriesTests {

    private static final String SUBJECT = "kc-patient-1";
    private static final UUID PATIENT = UUID.randomUUID();
    private static final UUID APPOINTMENT = UUID.randomUUID();
    private static final Instant START = Instant.parse("2027-03-01T14:00:00Z");

    private final PersonalAppointmentsReader appointments = mock(PersonalAppointmentsReader.class);
    private final PatientIdentityQuery identities = mock(PatientIdentityQuery.class);
    private final AppointmentPaymentQueries queries = new AppointmentPaymentQueries(appointments, identities);

    @ParameterizedTest
    @CsvSource({
        "PENDING, SANDBOX_PAYMENT_REQUIRED, true",
        "CONFIRMED, SANDBOX_PAYMENT_REQUIRED, false",
        "CANCELLED, SANDBOX_PAYMENT_REQUIRED, false",
        "CONFIRMED, FREE_STUDENT, false"
    })
    void onlyAPendingPaidAppointmentAwaitsAPayment(AppointmentStatus status, BillingMode mode, boolean expected) {
        when(identities.patientIdOf(SUBJECT)).thenReturn(Optional.of(PATIENT));
        appointmentOf(PATIENT, status, mode);

        assertThat(queries.isAwaitingPayment(APPOINTMENT, SUBJECT)).isEqualTo(expected);
    }

    @Test
    void unknownForeignAndProfilelessRequestsGetTheSameAnswer() {
        when(identities.patientIdOf(SUBJECT)).thenReturn(Optional.of(PATIENT));
        when(appointments.findById(APPOINTMENT)).thenReturn(Optional.empty());
        assertNotFound();

        appointmentOf(UUID.randomUUID(), AppointmentStatus.PENDING, BillingMode.SANDBOX_PAYMENT_REQUIRED);
        assertNotFound();

        when(identities.patientIdOf(SUBJECT)).thenReturn(Optional.empty());
        assertNotFound();
    }

    private void assertNotFound() {
        assertThatThrownBy(() -> queries.isAwaitingPayment(APPOINTMENT, SUBJECT))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Appointment " + APPOINTMENT + " not found");
    }

    private void appointmentOf(UUID patient, AppointmentStatus status, BillingMode mode) {
        when(appointments.findById(APPOINTMENT)).thenReturn(Optional.of(new StoredAppointment(patient,
                new AppointmentSummary(APPOINTMENT, UUID.randomUUID(), UUID.randomUUID(), START,
                        START.plusSeconds(900), status, mode, null))));
    }
}
