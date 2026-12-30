package ec.edu.uce.hospitaldia.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import ec.edu.uce.hospitaldia.shared.security.Role;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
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

/**
 * Weekly schedules through the HTTP endpoints with the real security chain and every real adapter on
 * PostgreSQL 15. A block must fit Monday to Friday, 07:30 to 16:00 America/Guayaquil (BR-01), and only an
 * administrator manages them. Every rejected request leaves the stored schedules untouched. Only synthetic
 * data is used.
 */
@SpringBootTest(classes = BackendApplication.class, properties = "spring.flyway.enabled=true")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext
@Testcontainers
class AdminScheduleIntegrationTests {

    private static final String OUTSIDE_HOURS = "SCHEDULE_OUTSIDE_INSTITUTIONAL_HOURS";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:15-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcClient jdbc;

    private final UUID professional = UUID.randomUUID();
    private final UUID block = UUID.randomUUID();

    @BeforeEach
    void aProfessionalWithAMorningBlock() {
        jdbc.sql("""
                TRUNCATE scheduling.appointments, payment.payments, catalog.working_schedules,
                    catalog.professionals, catalog.care_units
                """).update();
        UUID careUnit = UUID.randomUUID();
        jdbc.sql("INSERT INTO catalog.care_units (id, name, type) VALUES (?, 'Medicina General', 'MEDICAL')")
                .params(careUnit).update();
        jdbc.sql("""
                INSERT INTO catalog.professionals (id, user_id, care_unit_id, display_name)
                VALUES (?, ?, ?, 'Dra. Andrea Salazar')
                """).params(professional, UUID.randomUUID(), careUnit).update();
        jdbc.sql("""
                INSERT INTO catalog.working_schedules (id, professional_id, day_of_week, start_time, end_time, active)
                VALUES (?, ?, 1, '07:30', '12:00', TRUE)
                """).params(block, professional).update();
    }

    @ParameterizedTest
    @CsvSource({
        "MONDAY, 07:30, 16:00, 1",
        "TUESDAY, 07:30, 07:45, 2",
        "FRIDAY, 15:45, 16:00, 5"
    })
    void aBlockFromOpeningToClosingIsStored(String day, String start, String end, int isoDay) throws Exception {
        asAdmin(post(schedulesPath()).content(body(day, start, end)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.start").value(start))
                .andExpect(jsonPath("$.end").value(end))
                .andExpect(jsonPath("$.active").value(true));

        assertThat(storedBlocks()).contains(isoDay + " " + start + ":00 " + end + ":00 true");
    }

    @ParameterizedTest
    @CsvSource({
        "MONDAY, 07:15, 12:00",
        "MONDAY, 12:00, 16:15",
        "MONDAY, 07:15, 16:15",
        "SATURDAY, 08:00, 10:00",
        "SUNDAY, 08:00, 10:00"
    })
    void aBlockOutsideTheInstitutionalHoursIsRejectedAndNothingIsStored(String day, String start, String end)
            throws Exception {
        List<String> before = storedBlocks();

        asAdmin(post(schedulesPath()).content(body(day, start, end)))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.code").value(OUTSIDE_HOURS));

        assertThat(storedBlocks()).isEqualTo(before);
    }

    @ParameterizedTest
    @CsvSource({
        "{\"start\": \"07:15\"}",
        "{\"end\": \"16:15\"}",
        "{\"day\": \"SATURDAY\"}"
    })
    void aChangeOutsideTheInstitutionalHoursLeavesTheBlockAsItWas(String changes) throws Exception {
        List<String> before = storedBlocks();

        asAdmin(patch(schedulePath()).content(changes))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.code").value(OUTSIDE_HOURS));

        assertThat(storedBlocks()).isEqualTo(before);
    }

    @Test
    void aChangeUpToClosingTimeIsStored() throws Exception {
        asAdmin(patch(schedulePath()).content("{\"end\": \"16:00\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.end").value("16:00"));

        assertThat(storedBlocks()).containsExactly("1 07:30:00 16:00:00 true");
    }

    @Test
    void withoutTokenNothingIsReadOrChanged() throws Exception {
        List<String> before = storedBlocks();

        for (MockHttpServletRequestBuilder request : everyEndpoint()) {
            mockMvc.perform(request.contentType(MediaType.APPLICATION_JSON)).andExpect(status().isUnauthorized());
        }

        assertThat(storedBlocks()).isEqualTo(before);
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"PATIENT", "PROFESSIONAL"})
    void otherRolesAreForbiddenAndNothingChanges(Role role) throws Exception {
        List<String> before = storedBlocks();

        for (MockHttpServletRequestBuilder request : everyEndpoint()) {
            mockMvc.perform(request
                            .with(jwt().authorities(new SimpleGrantedAuthority(role.authority())))
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        }

        assertThat(storedBlocks()).isEqualTo(before);
    }

    private List<MockHttpServletRequestBuilder> everyEndpoint() {
        return List.of(get(schedulesPath()), post(schedulesPath()).content(body("MONDAY", "12:00", "16:00")),
                patch(schedulePath()).content("{\"active\": false}"));
    }

    private String schedulesPath() {
        return "/api/v1/admin/professionals/" + professional + "/schedules";
    }

    private String schedulePath() {
        return "/api/v1/admin/schedules/" + block;
    }

    private static String body(String day, String start, String end) {
        return "{\"day\": \"" + day + "\", \"start\": \"" + start + "\", \"end\": \"" + end + "\"}";
    }

    private ResultActions asAdmin(MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request
                .with(jwt().authorities(new SimpleGrantedAuthority(Role.ADMIN.authority())))
                .contentType(MediaType.APPLICATION_JSON));
    }

    /** Every stored block as "isoDay start end active", in a stable order. */
    private List<String> storedBlocks() {
        return jdbc.sql("""
                SELECT day_of_week, start_time, end_time, active FROM catalog.working_schedules
                WHERE professional_id = ? ORDER BY day_of_week, start_time, id
                """)
                .params(professional)
                .query((rs, rowNum) -> rs.getInt("day_of_week") + " " + rs.getString("start_time") + " "
                        + rs.getString("end_time") + " " + rs.getBoolean("active"))
                .list();
    }
}
