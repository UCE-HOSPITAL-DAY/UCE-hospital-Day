package ec.edu.uce.hospitaldia.catalog.infrastructure;

import java.time.LocalTime;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Inserts synthetic catalog rows for the integration tests. */
final class CatalogFixtures {

    private CatalogFixtures() {
    }

    static UUID insertCareUnit(JdbcClient jdbc, String name, boolean active) {
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO catalog.care_units (id, name, description, type, active)
                VALUES (:id, :name, 'Consulta', 'CONSULTATION', :active)
                """)
                .param("id", id).param("name", name).param("active", active)
                .update();
        return id;
    }

    static void setTariff(JdbcClient jdbc, UUID careUnitId, long amountMinor, String currency) {
        jdbc.sql("""
                UPDATE catalog.care_units SET demo_tariff_minor = :amountMinor, demo_tariff_currency = :currency
                WHERE id = :id
                """)
                .param("id", careUnitId).param("amountMinor", amountMinor).param("currency", currency)
                .update();
    }

    static UUID insertProfessional(JdbcClient jdbc, UUID careUnitId, String displayName, boolean active) {
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO catalog.professionals (id, user_id, care_unit_id, display_name, active)
                VALUES (:id, :userId, :careUnitId, :displayName, :active)
                """)
                .param("id", id).param("userId", UUID.randomUUID()).param("careUnitId", careUnitId)
                .param("displayName", displayName).param("active", active)
                .update();
        return id;
    }
    static void insertSchedule(JdbcClient jdbc, UUID professionalId, int dayOfWeek, LocalTime start, LocalTime end) {
        insertSchedule(jdbc, professionalId, dayOfWeek, start, end, true);
    }

    static void insertSchedule(
            JdbcClient jdbc, UUID professionalId, int dayOfWeek, LocalTime start, LocalTime end, boolean active) {
        jdbc.sql("""
                INSERT INTO catalog.working_schedules (id, professional_id, day_of_week, start_time, end_time, active)
                VALUES (:id, :professionalId, :dayOfWeek, :start, :end, :active)
                """)
                .param("id", UUID.randomUUID()).param("professionalId", professionalId)
                .param("dayOfWeek", dayOfWeek).param("start", start).param("end", end).param("active", active)
                .update();
    }    
}