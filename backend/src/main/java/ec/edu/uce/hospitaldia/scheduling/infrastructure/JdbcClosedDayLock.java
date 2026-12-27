package ec.edu.uce.hospitaldia.scheduling.infrastructure;

import ec.edu.uce.hospitaldia.scheduling.application.ClosedDayLock;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * PostgreSQL adapter of {@link ClosedDayLock}. The day lock is a transaction-level advisory lock keyed
 * by the day number, so PostgreSQL releases it on commit or rollback and a failed transaction never
 * keeps it.
 */
@Repository
class JdbcClosedDayLock implements ClosedDayLock {

    // Namespace of the advisory locks taken here, so they never mix with other advisory locks.
    private static final int CLOSED_DAY_LOCK = 136;

    private static final String LOCK_DAY_SHARED = "SELECT pg_advisory_xact_lock_shared(:namespace, :day)";

    private static final String LOCK_DAY_EXCLUSIVE = "SELECT pg_advisory_xact_lock(:namespace, :day)";

    private static final String ACTIVE_APPOINTMENTS_OF_DAY = """
            SELECT id
            FROM scheduling.appointments
            WHERE status IN ('PENDING', 'CONFIRMED')
              AND CAST(start_time AT TIME ZONE 'America/Guayaquil' AS DATE) = :closedDate
            ORDER BY start_time
            """;

    private final JdbcClient jdbc;

    JdbcClosedDayLock(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void lockForBooking(LocalDate localDay) {
        lock(LOCK_DAY_SHARED, localDay);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public List<UUID> lockForClosure(LocalDate closedDate) {
        lock(LOCK_DAY_EXCLUSIVE, closedDate);
        return jdbc.sql(ACTIVE_APPOINTMENTS_OF_DAY)
                .param("closedDate", closedDate)
                .query(UUID.class)
                .list();
    }

    private void lock(String sql, LocalDate day) {
        Objects.requireNonNull(day, "day");
        jdbc.sql(sql)
                .param("namespace", CLOSED_DAY_LOCK)
                .param("day", Math.toIntExact(day.toEpochDay()))
                .query()
                .singleRow();
    }
}
