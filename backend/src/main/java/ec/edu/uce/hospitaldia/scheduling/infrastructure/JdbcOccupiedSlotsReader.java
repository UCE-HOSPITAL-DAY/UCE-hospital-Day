package ec.edu.uce.hospitaldia.scheduling.infrastructure;

import ec.edu.uce.hospitaldia.scheduling.application.OccupiedSlotsReader;
import ec.edu.uce.hospitaldia.scheduling.domain.TimeSlot;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** PostgreSQL adapter for {@link OccupiedSlotsReader}, backed by {@code scheduling.appointments}. */
@Repository
class JdbcOccupiedSlotsReader implements OccupiedSlotsReader {

    private static final String FIND_ACTIVE = """
            SELECT start_time, end_time
            FROM scheduling.appointments
            WHERE professional_id = :professionalId
              AND status IN ('PENDING', 'CONFIRMED')
              AND start_time < :to
              AND end_time > :from
            ORDER BY start_time
            """;

    private final JdbcClient jdbcClient;

    JdbcOccupiedSlotsReader(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public List<TimeSlot> occupiedSlotsOf(UUID professionalId, Instant from, Instant to) {
        return jdbcClient.sql(FIND_ACTIVE)
                .param("professionalId", professionalId)
                .param("from", from.atOffset(ZoneOffset.UTC))
                .param("to", to.atOffset(ZoneOffset.UTC))
                .query((rs, rowNum) -> new TimeSlot(
                        rs.getObject("start_time", OffsetDateTime.class).toInstant(),
                        rs.getObject("end_time", OffsetDateTime.class).toInstant()))
                .list();
    }
}
