package ec.edu.uce.hospitaldia.scheduling.infrastructure;

import ec.edu.uce.hospitaldia.scheduling.application.PatientQuotaLock;
import ec.edu.uce.hospitaldia.scheduling.domain.PatientQuota;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Objects;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * PostgreSQL adapter of {@link PatientQuotaLock}. The per-patient lock is a transaction-level advisory
 * lock: PostgreSQL releases it on commit or rollback, so a failed booking never keeps it. The patient
 * is identified only by id, without reading Identity tables.
 *
 * <p>Only PENDING and CONFIRMED appointments that have not ended by the backend clock count (DP-352): a
 * past appointment that was never marked as attended does not block new bookings. One that ends
 * exactly now does not count; one in progress does.
 */
@Repository
class JdbcPatientQuotaLock implements PatientQuotaLock {

    // Namespace of the advisory locks taken here, so they never mix with other advisory locks.
    private static final int PATIENT_QUOTA_LOCK = 135;

    private static final String LOCK_PATIENT =
            "SELECT pg_advisory_xact_lock(:namespace, hashtext(CAST(:patientId AS TEXT)))";

    private static final String COUNT_ACTIVE = """
            SELECT count(*) AS active_total,
                   count(*) FILTER (WHERE care_unit_id = :careUnitId
                       AND CAST(start_time AT TIME ZONE 'America/Guayaquil' AS DATE) = :localDay)
                       AS active_same_unit_and_day
            FROM scheduling.appointments
            WHERE patient_id = :patientId
              AND status IN ('PENDING', 'CONFIRMED')
              AND end_time > :now
              AND id IS DISTINCT FROM :excludedId
            """;

    private final JdbcClient jdbc;
    private final Clock clock;

    JdbcPatientQuotaLock(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public PatientQuota lockAndRead(
            UUID patientId, UUID careUnitId, LocalDate localDay, UUID excludedAppointmentId) {
        Objects.requireNonNull(patientId, "patientId");
        Objects.requireNonNull(careUnitId, "careUnitId");
        Objects.requireNonNull(localDay, "localDay");

        jdbc.sql(LOCK_PATIENT)
                .param("namespace", PATIENT_QUOTA_LOCK)
                .param("patientId", patientId)
                .query()
                .singleRow();

        return jdbc.sql(COUNT_ACTIVE)
                .param("patientId", patientId)
                .param("careUnitId", careUnitId)
                .param("localDay", localDay)
                .param("excludedId", excludedAppointmentId)
                .param("now", clock.instant().atOffset(ZoneOffset.UTC))
                .query((row, rowNumber) -> new PatientQuota(
                        row.getInt("active_total"), row.getInt("active_same_unit_and_day")))
                .single();
    }
}
