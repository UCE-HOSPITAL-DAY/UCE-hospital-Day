package ec.edu.uce.hospitaldia.scheduling.infrastructure;

import ec.edu.uce.hospitaldia.scheduling.application.AppointmentRepository;
import ec.edu.uce.hospitaldia.scheduling.application.LockedAppointment;
import ec.edu.uce.hospitaldia.scheduling.application.SlotUnavailableException;
import ec.edu.uce.hospitaldia.scheduling.domain.Appointment;
import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentStatus;
import ec.edu.uce.hospitaldia.scheduling.domain.AttendanceOutcome;
import ec.edu.uce.hospitaldia.scheduling.domain.TimeSlot;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** PostgreSQL adapter for {@link AppointmentRepository}, backed by {@code scheduling.appointments}. */
@Repository
class JdbcAppointmentRepository implements AppointmentRepository {

    private static final String INSERT = """
            INSERT INTO scheduling.appointments
                (id, patient_id, professional_id, care_unit_id, start_time, end_time,
                 status, billing_mode, schedule_revision)
            VALUES
                (:id, :patientId, :professionalId, :careUnitId, :startTime, :endTime,
                 :status, :billingMode, :scheduleRevision)
            """;

    private static final String LOCK_FOR_CHANGE = """
            SELECT patient_id, professional_id, care_unit_id, status, start_time
            FROM scheduling.appointments
            WHERE id = :id
            FOR UPDATE
            """;

    private static final String MARK_CANCELLED = """
            UPDATE scheduling.appointments
            SET status = 'CANCELLED', cancellation_reason = :reason, updated_at = now()
            WHERE id = :id
            """;

    private static final String MARK_ATTENDANCE = """
            UPDATE scheduling.appointments
            SET status = :status, updated_at = now()
            WHERE id = :id
            """;

    private static final String MARK_CONFIRMED = """
            UPDATE scheduling.appointments
            SET status = 'CONFIRMED', updated_at = now()
            WHERE id = :id AND status = 'PENDING'
            RETURNING patient_id
            """;

    // Only a CONFIRMED appointment moves. The unique indexes never compare the row with itself.
    private static final String RESCHEDULE = """
            UPDATE scheduling.appointments
            SET start_time = :startTime, end_time = :endTime,
                schedule_revision = schedule_revision + 1, updated_at = now()
            WHERE id = :id AND status = 'CONFIRMED'
            RETURNING schedule_revision
            """;

    // Unique indexes of V7 that allow one active appointment per start time.
    private static final String PROFESSIONAL_SLOT_INDEX = "uk_appointments_professional_active_start";
    private static final String PATIENT_SLOT_INDEX = "uk_appointments_patient_active_start";

    private final JdbcClient jdbcClient;

    JdbcAppointmentRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public void save(Appointment appointment) {
        try {
            insert(appointment);
        } catch (DuplicateKeyException duplicate) {
            throw translate(duplicate);
        }
    }

    @Override
    public Optional<LockedAppointment> lockForChange(UUID appointmentId) {
        return jdbcClient.sql(LOCK_FOR_CHANGE)
                .param("id", appointmentId)
                .query((rs, rowNum) -> new LockedAppointment(
                        rs.getObject("patient_id", UUID.class),
                        rs.getObject("professional_id", UUID.class),
                        rs.getObject("care_unit_id", UUID.class),
                        AppointmentStatus.valueOf(rs.getString("status")),
                        rs.getObject("start_time", OffsetDateTime.class).toInstant()))
                .optional();
    }

    @Override
    public void markCancelled(UUID appointmentId, String reason) {
        jdbcClient.sql(MARK_CANCELLED)
                .param("id", appointmentId)
                .param("reason", reason)
                .update();
    }

    @Override
    public void markAttendance(UUID appointmentId, AttendanceOutcome outcome) {
        jdbcClient.sql(MARK_ATTENDANCE)
                .param("id", appointmentId)
                .param("status", outcome.status().name())
                .update();
    }

    @Override
    public Optional<UUID> markConfirmed(UUID appointmentId) {
        return jdbcClient.sql(MARK_CONFIRMED).param("id", appointmentId).query(UUID.class).optional();
    }

    @Override
    public long reschedule(UUID appointmentId, TimeSlot newSlot) {
        try {
            return jdbcClient.sql(RESCHEDULE)
                    .param("id", appointmentId)
                    .param("startTime", newSlot.start().atOffset(ZoneOffset.UTC))
                    .param("endTime", newSlot.end().atOffset(ZoneOffset.UTC))
                    .query(Long.class)
                    .optional()
                    .orElseThrow(() -> new IllegalStateException(
                            "Appointment " + appointmentId + " does not exist or is not CONFIRMED"));
        } catch (DuplicateKeyException duplicate) {
            throw translate(duplicate);
        }
    }

    private static RuntimeException translate(DuplicateKeyException duplicate) {
        String detail = String.valueOf(duplicate.getMostSpecificCause().getMessage());
        if (detail.contains(PROFESSIONAL_SLOT_INDEX)) {
            return new SlotUnavailableException("The slot is no longer available", duplicate);
        }
        if (detail.contains(PATIENT_SLOT_INDEX)) {
            return new SlotUnavailableException(
                    "The patient already has an active appointment at that time", duplicate);
        }
        return duplicate;
    }

    private void insert(Appointment appointment) {
        jdbcClient.sql(INSERT)
                .param("id", appointment.id())
                .param("patientId", appointment.patientId())
                .param("professionalId", appointment.professionalId())
                .param("careUnitId", appointment.careUnitId())
                .param("startTime", appointment.timeSlot().start().atOffset(ZoneOffset.UTC))
                .param("endTime", appointment.timeSlot().end().atOffset(ZoneOffset.UTC))
                .param("status", appointment.status().name())
                .param("billingMode", appointment.billingMode().name())
                .param("scheduleRevision", appointment.scheduleRevision().value())
                .update();
    }
}
