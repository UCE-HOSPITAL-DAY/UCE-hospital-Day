package ec.edu.uce.hospitaldia.catalog.infrastructure;

import static ec.edu.uce.hospitaldia.catalog.infrastructure.CatalogFixtures.insertCareUnit;
import static ec.edu.uce.hospitaldia.catalog.infrastructure.CatalogFixtures.insertProfessional;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import ec.edu.uce.hospitaldia.shared.security.Role;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Regression tests for the catalog API against a real PostgreSQL, through security, controller,
 * queries and repository (DP-106). Synthetic rows are inserted per test and rolled back afterwards.
 */
@SpringBootTest(classes = BackendApplication.class, properties = "spring.flyway.enabled=true")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers
@Transactional
class CatalogApiRegressionTests {

    private static final String UNITS_PATH = "/api/v1/units";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:15-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcClient jdbc;

    @Test
    void unitsAreListedWithoutTokenAndInactiveOnesAreExcluded() throws Exception {
        insertCareUnit(jdbc, "Zz Medicina General", true);
        insertCareUnit(jdbc, "Zz Odontología", true);
        insertCareUnit(jdbc, "Zz Cerrada", false);

        mockMvc.perform(get(UNITS_PATH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name", hasItems("Zz Medicina General", "Zz Odontología")))
                .andExpect(jsonPath("$[*].name", not(hasItem("Zz Cerrada"))));
    }

    @Test
    void professionalsOfAnActiveUnitExcludeInactiveProfessionals() throws Exception {
        UUID unit = insertCareUnit(jdbc, "Zz Medicina General", true);
        insertProfessional(jdbc, unit, "Ana Torres", true);
        insertProfessional(jdbc, unit, "Luis Vera", true);
        insertProfessional(jdbc, unit, "Pedro Inactivo", false);

        mockMvc.perform(get(professionalsPath(unit)).with(patient()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].displayName", contains("Ana Torres", "Luis Vera")));
    }

    @Test
    void inactiveUnitCannotBeSelectedButItsRecordsArePreserved() throws Exception {
        UUID closed = insertCareUnit(jdbc, "Zz Cerrada", false);
        insertProfessional(jdbc, closed, "Ana Torres", true);

        mockMvc.perform(get(professionalsPath(closed)).with(patient())).andExpect(status().isNotFound());

        Long preservedProfessionals = jdbc.sql("SELECT count(*) FROM catalog.professionals WHERE care_unit_id = :id")
                .param("id", closed).query(Long.class).single();
        assertThat(preservedProfessionals).isEqualTo(1L);
    }

    @Test
    void unknownUnitReturns404() throws Exception {
        mockMvc.perform(get(professionalsPath(UUID.randomUUID())).with(patient()))
                .andExpect(status().isNotFound());
    }

    @Test
    void professionalsRequireTheTokenAndThePatientRole() throws Exception {
        UUID unit = insertCareUnit(jdbc, "Zz Medicina General", true);

        mockMvc.perform(get(professionalsPath(unit))).andExpect(status().isUnauthorized());
        mockMvc.perform(get(professionalsPath(unit)).with(jwtWithRole(Role.ADMIN)))
                .andExpect(status().isForbidden());
    }

    private static String professionalsPath(UUID careUnitId) {
        return UNITS_PATH + "/" + careUnitId + "/professionals";
    }

    private static JwtRequestPostProcessor patient() {
        return jwtWithRole(Role.PATIENT);
    }

    private static JwtRequestPostProcessor jwtWithRole(Role role) {
        return jwt().authorities(new SimpleGrantedAuthority(role.authority()));
    }
}
