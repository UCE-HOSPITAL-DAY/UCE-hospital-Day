package ec.edu.uce.hospitaldia.scheduling.infrastructure;

import ec.edu.uce.hospitaldia.scheduling.application.AppointmentEvents;
import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentAttendanceRecorded;
import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentCancelled;
import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentConfirmed;
import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentRescheduled;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** PostgreSQL adapter for {@link AppointmentEvents}, backed by {@code scheduling.appointment_events}. */
@Repository
class JdbcAppointmentEvents implements AppointmentEvents {

    private static final String INSERT = """
            INSERT INTO scheduling.appointment_events
                (id, appointment_id, event_type, actor_id, reason, note, occurred_at)
            VALUES
                (:id, :appointmentId, :eventType, :actorId, :reason, :note, :occurredAt)
            """;

    private final JdbcClient jdbcClient;

    JdbcAppointmentEvents(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public void record(AppointmentCancelled event) {
        insert("APPOINTMENT_CANCELLED", event.appointmentId(), event.actorId(), event.reason(), event.note(),
                event.occurredAt());
    }

    /** DP-158 stores who moved the appointment and when; DP-159 adds the schedule revisions. */
    @Override
    public void record(AppointmentRescheduled event) {
        insert("APPOINTMENT_RESCHEDULED", event.appointmentId(), event.actorId(), null, null, event.occurredAt());
    }

    /** The event type already says which result was recorded, so attendance has no reason. */
    @Override
    public void record(AppointmentAttendanceRecorded event) {
        insert("APPOINTMENT_" + event.outcome().name(), event.appointmentId(), event.actorId(), null, null,
                event.occurredAt());
    }

    @Override
    public void record(AppointmentConfirmed event) {
        insert("APPOINTMENT_CONFIRMED", event.appointmentId(), event.actorId(), event.reason(), null,
                event.occurredAt());
    }

    private void insert(
            String eventType, UUID appointmentId, UUID actorId, String reason, String note, Instant occurredAt) {
        jdbcClient.sql(INSERT)
                .param("id", UUID.randomUUID())
                .param("appointmentId", appointmentId)
                .param("eventType", eventType)
                .param("actorId", actorId)
                .param("reason", reason)
                .param("note", note)
                .param("occurredAt", occurredAt.atOffset(ZoneOffset.UTC))
                .update();
    }
}
