package ec.edu.uce.hospitaldia.scheduling.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentStatus;
import ec.edu.uce.hospitaldia.scheduling.domain.BillingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class GetProfessionalAgendaTests {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 28);
    private static final UUID PROFESSIONAL_USER = UUID.randomUUID();
    private static final UUID PROFESSIONAL_ID = UUID.randomUUID();
    private static final Instant START = Instant.parse("2026-12-28T13:00:00Z");
    private static final AppointmentSummary APPOINTMENT = new AppointmentSummary(
            UUID.randomUUID(), PROFESSIONAL_ID, UUID.randomUUID(), START, START.plusSeconds(900),
            AppointmentStatus.CONFIRMED, BillingMode.FREE_STUDENT, null);

    private final ProfessionalAgendaReader agenda = mock(ProfessionalAgendaReader.class);
    private final PatientIdentityQuery identities = mock(PatientIdentityQuery.class);
    private final ProfessionalUserQuery professionalUsers = mock(ProfessionalUserQuery.class);
    private final GetProfessionalAgenda getProfessionalAgenda =
            new GetProfessionalAgenda(agenda, identities, professionalUsers);

    @BeforeEach
    void linkTheProfessional() {
        when(identities.patientIdOf("professional-sub")).thenReturn(Optional.of(PROFESSIONAL_USER));
        when(professionalUsers.professionalIdOf(PROFESSIONAL_USER)).thenReturn(Optional.of(PROFESSIONAL_ID));
        when(agenda.agendaOf(PROFESSIONAL_ID, DAY)).thenReturn(List.of(APPOINTMENT));
    }

    @Test
    void theSignedInProfessionalSeesTheirOwnAgenda() {
        assertThat(getProfessionalAgenda.agendaOf("professional-sub", DAY)).containsExactly(APPOINTMENT);
        verify(agenda).agendaOf(PROFESSIONAL_ID, DAY);
    }

    @Test
    void aUserWhoIsNotAProfessionalGetsAnEmptyAgenda() {
        when(identities.patientIdOf("patient-sub")).thenReturn(Optional.of(UUID.randomUUID()));

        assertThat(getProfessionalAgenda.agendaOf("patient-sub", DAY)).isEmpty();
        verify(agenda, never()).agendaOf(any(), any());
    }

    @Test
    void aUserWithoutALocalProfileGetsAnEmptyAgenda() {
        assertThat(getProfessionalAgenda.agendaOf("unknown-sub", DAY)).isEmpty();
        verify(agenda, never()).agendaOf(any(), any());
    }
}