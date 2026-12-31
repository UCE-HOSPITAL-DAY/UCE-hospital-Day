package ec.edu.uce.hospitaldia.scheduling.infrastructure;

import ec.edu.uce.hospitaldia.scheduling.application.AdminAppointmentFilter;
import ec.edu.uce.hospitaldia.scheduling.application.AdminAppointmentsReader;
import ec.edu.uce.hospitaldia.scheduling.application.StoredAppointment;
import ec.edu.uce.hospitaldia.scheduling.domain.AvailabilityCalculator;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** PostgreSQL adapter for {@link AdminAppointmentsReader}, backed by {@code scheduling.appointments}. */
@Repository
class JdbcAdminAppointmentsReader implements AdminAppointmentsReader {

    private static final String COLUMNS = """
            SELECT id, patient_id, professional_id, care_unit_id, start_time, end_time,
                   status, billing_mode, cancellation_reason
            FROM scheduling.appointments
            """;

    private final JdbcClient jdbcClient;

    JdbcAdminAppointmentsReader(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public List<StoredAppointment> find(AdminAppointmentFilter filter, int limit, long offset) {
        String sql = COLUMNS + where(filter) + " ORDER BY start_time DESC, id DESC LIMIT :limit OFFSET :offset";
        return bind(jdbcClient.sql(sql), filter)
                .param("limit", limit)
                .param("offset", offset)
                .query((rs, rowNum) -> new StoredAppointment(
                        rs.getObject("patient_id", UUID.class), JdbcPersonalAppointmentsReader.toSummary(rs)))
                .list();
    }

    @Override
    public long count(AdminAppointmentFilter filter) {
        return bind(jdbcClient.sql("SELECT COUNT(*) FROM scheduling.appointments" + where(filter)), filter)
                .query(Long.class)
                .single();
    }

    // Only fixed SQL fragments are added; every value is a bound parameter.
    private static String where(AdminAppointmentFilter filter) {
        StringBuilder where = new StringBuilder(" WHERE TRUE");
        if (filter.professionalId() != null) {
            where.append(" AND professional_id = :professionalId");
        }
        if (filter.careUnitId() != null) {
            where.append(" AND care_unit_id = :careUnitId");
        }
        if (filter.date() != null) {
            where.append(" AND start_time >= :dayStart AND start_time < :dayEnd");
        }
        if (filter.status() != null) {
            where.append(" AND status = :status");
        }
        return where.toString();
    }

    private static JdbcClient.StatementSpec bind(JdbcClient.StatementSpec statement, AdminAppointmentFilter filter) {
        if (filter.professionalId() != null) {
            statement = statement.param("professionalId", filter.professionalId());
        }
        if (filter.careUnitId() != null) {
            statement = statement.param("careUnitId", filter.careUnitId());
        }
        if (filter.date() != null) {
            // The date is a Guayaquil day; the column is UTC.
            statement = statement
                    .param("dayStart", filter.date().atStartOfDay(AvailabilityCalculator.INSTITUTION_ZONE)
                            .toOffsetDateTime().withOffsetSameInstant(ZoneOffset.UTC))
                    .param("dayEnd", filter.date().plusDays(1).atStartOfDay(AvailabilityCalculator.INSTITUTION_ZONE)
                            .toOffsetDateTime().withOffsetSameInstant(ZoneOffset.UTC));
        }
        if (filter.status() != null) {
            statement = statement.param("status", filter.status().name());
        }
        return statement;
    }
}
