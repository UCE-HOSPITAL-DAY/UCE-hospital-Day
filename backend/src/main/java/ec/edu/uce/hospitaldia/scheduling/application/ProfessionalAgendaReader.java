package ec.edu.uce.hospitaldia.scheduling.application;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Output port: the appointments of one professional on one America/Guayaquil day. */
public interface ProfessionalAgendaReader {

    /**
     * Returns the professional's appointments that start on the day, in every status, ordered by
     * start time and then by identifier.
     */
    List<AppointmentSummary> agendaOf(UUID professionalId, LocalDate day);
}