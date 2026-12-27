package ec.edu.uce.hospitaldia.scheduling.infrastructure;

import ec.edu.uce.hospitaldia.scheduling.application.AppointmentRepository;
import ec.edu.uce.hospitaldia.scheduling.domain.Appointment;
import java.time.ZoneOffset;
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

    private final JdbcClient jdbcClient;

    JdbcAppointmentRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public void save(Appointment appointment) {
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
