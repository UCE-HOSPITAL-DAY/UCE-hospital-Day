package ec.edu.uce.hospitaldia.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import ec.edu.uce.hospitaldia.backend.BackendApplication;
import ec.edu.uce.hospitaldia.shared.security.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** DP-165: manages care units through the HTTP endpoints with every real adapter on PostgreSQL 15. */
@SpringBootTest(classes = BackendApplication.class, properties = "spring.flyway.enabled=true")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext
@Testcontainers
class AdminCareUnitIntegrationTests {

    private static final String PATH = "/api/v1/admin/units";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:15-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcClient jdbc;

    @BeforeEach
    void emptyCatalog() {
        jdbc.sql("TRUNCATE catalog.working_schedules, catalog.professionals, catalog.care_units").update();
    }

    @Test
    void aUnitIsCreatedPricedDeactivatedAndActivatedAgain() throws Exception {
        String unit = PATH + "/" + create("Medicina General");
        publicUnits().andExpect(jsonPath("$[*].name", contains("Medicina General")));

        change(unit, "{\"tariff\": {\"amountMinor\": 1500, \"currency\": \"USD\"}}")
                .andExpect(jsonPath("$.tariff.amountMinor").value(1500));
        change(unit, "{\"tariff\": {\"amountMinor\": 2500, \"currency\": \"USD\"}, \"description\": \"Consulta\"}")
                .andExpect(jsonPath("$.tariff.amountMinor").value(2500))
                .andExpect(jsonPath("$.name").value("Medicina General"))
                .andExpect(jsonPath("$.description").value("Consulta"));

        change(unit, "{\"active\": false}").andExpect(jsonPath("$.active").value(false));
        publicUnits().andExpect(jsonPath("$", empty()));
        asAdmin(get(unit))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false))
                .andExpect(jsonPath("$.tariff.amountMinor").value(2500));
        asAdmin(get(PATH))
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].active").value(false));

        change(unit, "{\"active\": true, \"tariff\": null}")
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.tariff").isEmpty());
        publicUnits().andExpect(jsonPath("$[*].name", contains("Medicina General")));
    }

    @Test
    void aRepeatedNameIsAConflictAndTheWholeChangeIsRolledBack() throws Exception {
        create("Medicina General");
        String dental = PATH + "/" + create("Odontología");

        asAdmin(post(PATH).content(body("Medicina General")))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CARE_UNIT_NAME_TAKEN"));
        asAdmin(patch(dental).content("{\"name\": \"Medicina General\", \"active\": false}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CARE_UNIT_NAME_TAKEN"));

        assertThat(jdbc.sql("SELECT name FROM catalog.care_units WHERE active ORDER BY name")
                .query(String.class).list()).containsExactly("Medicina General", "Odontología");
    }

    @Test
    void theLongestTextsAreAccepted() throws Exception {
        // PostgreSQL counts characters, so a character outside the basic plane counts as one.
        asAdmin(post(PATH).content("""
                {"name": "%s", "description": "%s", "type": "%s"}
                """.formatted("😀".repeat(150), "ñ".repeat(500), "T".repeat(50))))
                .andExpect(status().isCreated());
    }

    private String create(String name) throws Exception {
        return JsonPath.read(asAdmin(post(PATH).content(body(name)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.active").value(true))
                .andReturn().getResponse().getContentAsString(), "$.id");
    }

    private static String body(String name) {
        return "{\"name\": \"" + name + "\", \"description\": \"\", \"type\": \"MEDICAL\"}";
    }

    private ResultActions change(String unit, String body) throws Exception {
        return asAdmin(patch(unit).content(body)).andExpect(status().isOk());
    }

    private ResultActions publicUnits() throws Exception {
        return mockMvc.perform(get("/api/v1/units")).andExpect(status().isOk());
    }

    private ResultActions asAdmin(MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request
                .with(jwt().authorities(new SimpleGrantedAuthority(Role.ADMIN.authority())))
                .contentType(MediaType.APPLICATION_JSON));
    }
}
