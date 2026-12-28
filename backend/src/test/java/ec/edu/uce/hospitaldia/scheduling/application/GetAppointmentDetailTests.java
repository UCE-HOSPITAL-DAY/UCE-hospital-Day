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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class GetAppointmentDetailTests {

    private static final UUID APPOINTMENT_ID = UUID.randomUUID();
    private static final UUID PATIENT_USER = UUID.randomUUID();
    private static final UUID PROFESSIONAL_ID = UUID.randomUUID();
    private static final UUID PROFESSIONAL_USER = UUID.randomUUID();
    private static final Instant START = Instant.parse("2026-12-28T13:00:00Z");
    private static final AppointmentSummary SUMMARY = new AppointmentSummary(
            APPOINTMENT_ID, PROFESSIONAL_ID, UUID.randomUUID(), START, START.plusSeconds(900),
            AppointmentStatus.CONFIRMED, BillingMode.FREE_STUDENT, null);

    private final PersonalAppointmentsReader appointments = mock(PersonalAppointmentsReader.class);
    private final PatientIdentityQuery identities = mock(PatientIdentityQuery.class);
    private final ProfessionalUserQuery professionalUsers = mock(ProfessionalUserQuery.class);
    private final GetAppointmentDetail getAppointmentDetail =
            new GetAppointmentDetail(appointments, identities, professionalUsers);

    @BeforeEach
    void storeTheAppointment() {
        when(appointments.findById(APPOINTMENT_ID))
                .thenReturn(Optional.of(new StoredAppointment(PATIENT_USER, SUMMARY)));
        when(identities.patientIdOf("patient-sub")).thenReturn(Optional.of(PATIENT_USER));
        when(identities.patientIdOf("professional-sub")).thenReturn(Optional.of(PROFESSIONAL_USER));
        when(identities.patientIdOf("other-sub")).thenReturn(Optional.of(UUID.randomUUID()));
        when(professionalUsers.userIdOf(PROFESSIONAL_ID)).thenReturn(Optional.of(PROFESSIONAL_USER));
    }

    @Test
    void theOwnerSeesTheAppointment() {
        assertThat(detailFor("patient-sub")).isEqualTo(SUMMARY);
    }

    @Test
    void theAssignedProfessionalSeesTheAppointment() {
        assertThat(detailFor("professional-sub")).isEqualTo(SUMMARY);
    }

    @Test
    void anAdministratorSeesTheAppointmentWithoutALocalProfile() {
        AppointmentViewer admin = new AppointmentViewer("admin-sub", true);

        assertThat(getAppointmentDetail.detailOf(APPOINTMENT_ID, admin)).isEqualTo(SUMMARY);
    }

    @Test
    void anUnrelatedUserGetsTheSameAnswerAsForAMissingAppointment() {
        assertThatThrownBy(() -> detailFor("other-sub"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Appointment " + APPOINTMENT_ID + " not found");
    }

    @Test
    void aUserWithoutALocalProfileCannotSeeTheAppointment() {
        assertThatThrownBy(() -> detailFor("unknown-sub")).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void anotherProfessionalCannotSeeTheAppointment() {
        when(professionalUsers.userIdOf(PROFESSIONAL_ID)).thenReturn(Optional.of(UUID.randomUUID()));

        assertThatThrownBy(() -> detailFor("professional-sub")).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void aMissingAppointmentIsNotFoundEvenForAnAdministrator() {
        UUID missing = UUID.randomUUID();

        assertThatThrownBy(() -> getAppointmentDetail.detailOf(missing, new AppointmentViewer("admin-sub", true)))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Appointment " + missing + " not found");
    }

    private AppointmentSummary detailFor(String subject) {
        return getAppointmentDetail.detailOf(APPOINTMENT_ID, new AppointmentViewer(subject, false));
    }
}