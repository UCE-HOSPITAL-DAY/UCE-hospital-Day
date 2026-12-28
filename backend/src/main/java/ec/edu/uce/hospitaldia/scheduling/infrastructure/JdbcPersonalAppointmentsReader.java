package ec.edu.uce.hospitaldia.scheduling.infrastructure;

import ec.edu.uce.hospitaldia.scheduling.application.AppointmentHistoryPage;
import ec.edu.uce.hospitaldia.scheduling.application.AppointmentSummary;
import ec.edu.uce.hospitaldia.scheduling.application.PersonalAppointmentsReader;
import ec.edu.uce.hospitaldia.scheduling.application.StoredAppointment;
import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentStatus;
import ec.edu.uce.hospitaldia.scheduling.domain.BillingMode;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** PostgreSQL adapter for {@link PersonalAppointmentsReader}, backed by {@code scheduling.appointments}. */
@Repository
class JdbcPersonalAppointmentsReader implements PersonalAppointmentsReader {

    // The owner filter runs in SQL so another patient's rows never leave the database.
    private static final String FIND_PAGE = """
            SELECT id, professional_id, care_unit_id, start_time, end_time,
                   status, billing_mode, cancellation_reason
            FROM scheduling.appointments
            WHERE patient_id = :patientId
            ORDER BY start_time DESC, id DESC
            LIMIT :size OFFSET :offset
            """;

    private static final String COUNT = """
            SELECT COUNT(*)
            FROM scheduling.appointments
            WHERE patient_id = :patientId
            """;

    private static final String FIND_BY_ID = """
            SELECT id, patient_id, professional_id, care_unit_id, start_time, end_time,
                   status, billing_mode, cancellation_reason
            FROM scheduling.appointments
            WHERE id = :id
            """;

    private final JdbcClient jdbcClient;

    JdbcPersonalAppointmentsReader(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public AppointmentHistoryPage historyOf(UUID patientId, int page, int size) {
        List<AppointmentSummary> items = jdbcClient.sql(FIND_PAGE)
                .param("patientId", patientId)
                .param("size", size)
                .param("offset", (long) page * size)
                .query((rs, rowNum) -> toSummary(rs))
                .list();
        long totalItems = jdbcClient.sql(COUNT)
                .param("patientId", patientId)
                .query(Long.class)
                .single();
        return new AppointmentHistoryPage(items, page, size, totalItems);
    }

    @Override
    public Optional<StoredAppointment> findById(UUID appointmentId) {
        return jdbcClient.sql(FIND_BY_ID)
                .param("id", appointmentId)
                .query((rs, rowNum) -> new StoredAppointment(
                        rs.getObject("patient_id", UUID.class), toSummary(rs)))
                .optional();
    }

    // Shared with the agenda reader so both map an appointment row the same way.
    static AppointmentSummary toSummary(ResultSet rs) throws SQLException {
        return new AppointmentSummary(
                rs.getObject("id", UUID.class),
                rs.getObject("professional_id", UUID.class),
                rs.getObject("care_unit_id", UUID.class),
                rs.getObject("start_time", OffsetDateTime.class).toInstant(),
                rs.getObject("end_time", OffsetDateTime.class).toInstant(),
                AppointmentStatus.valueOf(rs.getString("status")),
                BillingMode.valueOf(rs.getString("billing_mode")),
                rs.getString("cancellation_reason"));
    }
}