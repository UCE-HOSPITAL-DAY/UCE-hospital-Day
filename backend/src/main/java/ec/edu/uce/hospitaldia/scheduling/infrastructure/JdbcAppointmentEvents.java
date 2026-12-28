package ec.edu.uce.hospitaldia.scheduling.infrastructure;

import ec.edu.uce.hospitaldia.scheduling.application.AppointmentEvents;
import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentCancelled;
import java.time.ZoneOffset;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** PostgreSQL adapter for {@link AppointmentEvents}, backed by {@code scheduling.appointment_events}. */
@Repository
class JdbcAppointmentEvents implements AppointmentEvents {

    private static final String INSERT = """
            INSERT INTO scheduling.appointment_events
                (id, appointment_id, event_type, actor_id, reason, occurred_at)
            VALUES
                (:id, :appointmentId, 'APPOINTMENT_CANCELLED', :actorId, :reason, :occurredAt)
            """;

    private final JdbcClient jdbcClient;

    JdbcAppointmentEvents(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public void record(AppointmentCancelled event) {
        jdbcClient.sql(INSERT)
                .param("id", UUID.randomUUID())
                .param("appointmentId", event.appointmentId())
                .param("actorId", event.actorId())
                .param("reason", event.reason())
                .param("occurredAt", event.occurredAt().atOffset(ZoneOffset.UTC))
                .update();
    }
}
