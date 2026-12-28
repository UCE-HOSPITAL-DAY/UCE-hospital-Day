package ec.edu.uce.hospitaldia.scheduling.application;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Service;

/**
 * Returns the appointments of one day to the professional who is signed in. The professional is
 * always taken from the token, never from the request, so another professional's agenda cannot be
 * asked for.
 */
@Service
public class GetProfessionalAgenda {

    private final ProfessionalAgendaReader agenda;
    private final PatientIdentityQuery identities;
    private final ProfessionalUserQuery professionalUsers;

    public GetProfessionalAgenda(
            ProfessionalAgendaReader agenda,
            PatientIdentityQuery identities,
            ProfessionalUserQuery professionalUsers) {
        this.agenda = agenda;
        this.identities = identities;
        this.professionalUsers = professionalUsers;
    }

    /**
     * Returns the signed-in professional's appointments of the day, or an empty list when the user
     * is not linked to a professional.
     *
     * @param subject the {@code sub} claim of the validated token
     * @param day the America/Guayaquil day
     */
    public List<AppointmentSummary> agendaOf(String subject, LocalDate day) {
        Objects.requireNonNull(subject, "subject must not be null");
        Objects.requireNonNull(day, "day must not be null");
        // Identity uses the same user id for the patient and for the professional's account.
        return identities.patientIdOf(subject)
                .flatMap(professionalUsers::professionalIdOf)
                .map(professionalId -> agenda.agendaOf(professionalId, day))
                .orElse(List.of());
    }
}