package ec.edu.uce.hospitaldia.scheduling.infrastructure;

import ec.edu.uce.hospitaldia.scheduling.application.AppointmentSummary;
import ec.edu.uce.hospitaldia.scheduling.application.ProfessionalAgendaReader;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** PostgreSQL adapter for {@link ProfessionalAgendaReader}, backed by {@code scheduling.appointments}. */
@Repository
class JdbcProfessionalAgendaReader implements ProfessionalAgendaReader {

    // The professional filter runs in SQL so another professional's rows never leave the database.
    private static final String FIND_DAY = """
            SELECT id, professional_id, care_unit_id, start_time, end_time,
                   status, billing_mode, cancellation_reason
            FROM scheduling.appointments
            WHERE professional_id = :professionalId
              AND CAST(start_time AT TIME ZONE 'America/Guayaquil' AS DATE) = :day
            ORDER BY start_time, id
            """;

    private final JdbcClient jdbcClient;

    JdbcProfessionalAgendaReader(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public List<AppointmentSummary> agendaOf(UUID professionalId, LocalDate day) {
        return jdbcClient.sql(FIND_DAY)
                .param("professionalId", professionalId)
                .param("day", day)
                .query((rs, rowNum) -> JdbcPersonalAppointmentsReader.toSummary(rs))
                .list();
    }
}