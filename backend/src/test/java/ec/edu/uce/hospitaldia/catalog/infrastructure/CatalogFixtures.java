package ec.edu.uce.hospitaldia.catalog.infrastructure;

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
}
