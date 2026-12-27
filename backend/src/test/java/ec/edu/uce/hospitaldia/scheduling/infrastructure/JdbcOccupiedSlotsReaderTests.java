package ec.edu.uce.hospitaldia.scheduling.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import ec.edu.uce.hospitaldia.scheduling.domain.TimeSlot;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Integration tests for {@link JdbcOccupiedSlotsReader} against PostgreSQL 15; each test is rolled back. */
@JdbcTest(properties = "spring.flyway.enabled=true")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ContextConfiguration(classes = BackendApplication.class)
@Import(JdbcOccupiedSlotsReader.class)
@ActiveProfiles("test")
@DirtiesContext
@Testcontainers
class JdbcOccupiedSlotsReaderTests {

    private static final Instant EIGHT = Instant.parse("2026-12-28T13:00:00Z");
    private static final UUID PROFESSIONAL = UUID.randomUUID();

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:15-alpine");

    @Autowired
    private JdbcOccupiedSlotsReader occupiedSlots;

    @Autowired
    private JdbcClient jdbc;

    @Test
    void returnsOnlyTheActiveAppointmentsOfTheProfessional() {
        insert(PROFESSIONAL, slot(1), "CONFIRMED");
        insert(PROFESSIONAL, slot(0), "PENDING");
        insert(PROFESSIONAL, slot(2), "CANCELLED");
        insert(PROFESSIONAL, slot(3), "ATTENDED");
        insert(PROFESSIONAL, slot(4), "NO_SHOW");
        insert(UUID.randomUUID(), slot(5), "CONFIRMED");

        assertThat(occupiedSlots.occupiedSlotsOf(PROFESSIONAL, EIGHT, slot(10).start()))
                .containsExactly(slot(0), slot(1));
    }

    @Test
    void returnsOnlyTheAppointmentsThatOverlapThePeriod() {
        for (int index = 0; index < 4; index++) {
            insert(PROFESSIONAL, slot(index), "CONFIRMED");
        }

        assertThat(occupiedSlots.occupiedSlotsOf(PROFESSIONAL, slot(1).start().plusSeconds(60), slot(3).start()))
                .containsExactly(slot(1), slot(2));
        assertThat(occupiedSlots.occupiedSlotsOf(PROFESSIONAL, slot(1).start(), slot(2).start()))
                .containsExactly(slot(1));
    }

    private static TimeSlot slot(int index) {
        return TimeSlot.startingAt(EIGHT.plus(TimeSlot.DURATION.multipliedBy(index)));
    }

    private void insert(UUID professional, TimeSlot slot, String status) {
        jdbc.sql("""
                INSERT INTO scheduling.appointments
                    (id, patient_id, professional_id, care_unit_id, start_time, end_time, status, billing_mode)
                VALUES (:id, :patient, :professional, :unit, :start, :end, :status, 'FREE_STUDENT')
                """)
                .param("id", UUID.randomUUID())
                .param("patient", UUID.randomUUID())
                .param("professional", professional)
                .param("unit", UUID.randomUUID())
                .param("start", slot.start().atOffset(ZoneOffset.UTC))
                .param("end", slot.end().atOffset(ZoneOffset.UTC))
                .param("status", status)
                .update();
    }
}
