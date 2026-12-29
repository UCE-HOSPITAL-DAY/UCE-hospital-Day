package ec.edu.uce.hospitaldia.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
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
import ec.edu.uce.hospitaldia.catalog.application.CatalogQueries;
import ec.edu.uce.hospitaldia.catalog.application.ConfiguredTariff;
import ec.edu.uce.hospitaldia.scheduling.application.BillingDecision;
import ec.edu.uce.hospitaldia.scheduling.application.BillingResolver;
import ec.edu.uce.hospitaldia.scheduling.application.PatientEmail;
import ec.edu.uce.hospitaldia.scheduling.domain.BillingMode;
import ec.edu.uce.hospitaldia.scheduling.domain.PriceSnapshot;
import ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException;
import ec.edu.uce.hospitaldia.shared.security.Role;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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
 * DP-165: manages care units through the HTTP endpoints with every real adapter on PostgreSQL 15.
 * DP-167: regression tests of the tariff rules (BR-34) and of the logical deactivation (BR-09).
 */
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

    @Autowired
    private CatalogQueries catalogQueries;

    @Autowired
    private BillingResolver billingResolver;

    @BeforeEach
    void emptyCatalog() {
        jdbc.sql("""
                TRUNCATE scheduling.appointments, payment.payments, identity.student_roster,
                    catalog.working_schedules, catalog.professionals, catalog.care_units
                """).update();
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

    @ParameterizedTest
    @ValueSource(strings = {
        "{\"amountMinor\": 2500, \"currency\": \"usd\"}",
        "{\"amountMinor\": 2500, \"currency\": \"US\"}",
        "{\"amountMinor\": 2500, \"currency\": \"USDT\"}",
        "{\"amountMinor\": 2500, \"currency\": \"\"}",
        "{\"amountMinor\": 2500, \"currency\": 840}",
        "{\"amountMinor\": 2500, \"currency\": [\"USD\"]}",
        "{\"amountMinor\": \"2500\", \"currency\": \"USD\"}",
        "{\"amountMinor\": \"abc\", \"currency\": \"USD\"}",
        "{\"amountMinor\": true, \"currency\": \"USD\"}",
        "{\"amountMinor\": [2500], \"currency\": \"USD\"}",
        "\"\"",
        "\"2500 USD\"",
        "[]",
        "false"
    })
    void aMalformedTariffChangesNothing(String tariff) throws Exception {
        String unit = PATH + "/" + create("Medicina General");
        change(unit, "{\"tariff\": {\"amountMinor\": 1500, \"currency\": \"USD\"}}");
        List<String> before = rows("catalog.care_units");

        asAdmin(post(PATH).content(body("Odontología").replace("}", ", \"tariff\": " + tariff + "}")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
        asAdmin(patch(unit).content("{\"name\": \"Odontología\", \"tariff\": " + tariff + "}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));

        assertThat(rows("catalog.care_units")).isEqualTo(before);
    }

    /** BR-09: an inactive unit takes no new reservations and its historical records stay. */
    @Test
    void aDeactivatedUnitHasNoTariffForNewBookingsAndKeepsItsHistory() throws Exception {
        UUID id = UUID.fromString(create("Medicina General"));
        String unit = PATH + "/" + id;
        change(unit, "{\"tariff\": {\"amountMinor\": 1500, \"currency\": \"USD\"}}");
        insertHistory(id);
        List<String> unitBefore = rows("catalog.care_units");
        List<String> historyBefore = history();

        change(unit, "{\"active\": false}");

        assertThatThrownBy(() -> catalogQueries.serviceTariffOf(id)).isInstanceOf(ResourceNotFoundException.class);
        assertThat(rows("catalog.care_units")).hasSize(1);
        assertThat(history()).isEqualTo(historyBefore);

        change(unit, "{\"active\": true}");

        assertThat(catalogQueries.serviceTariffOf(id)).contains(new ConfiguredTariff(1500, "USD"));
        assertThat(rows("catalog.care_units")).isEqualTo(unitBefore);
        assertThat(history()).isEqualTo(historyBefore);
    }

    /** BR-34: whoever has no verified student exemption pays the same, whatever their relation to UCE. */
    @Test
    void everyPatientWithoutTheExemptionGetsTheConfiguredTariff() throws Exception {
        UUID id = UUID.fromString(create("Medicina General"));
        change(PATH + "/" + id, "{\"tariff\": {\"amountMinor\": 1500, \"currency\": \"USD\"}}");
        jdbc.sql("""
                INSERT INTO identity.student_roster (email, active)
                VALUES ('sofia.student@uce-demo.test', TRUE), ('former.student@uce-demo.test', FALSE)
                """).update();

        List<PatientEmail> patients = List.of(
                new PatientEmail("carla.faculty@uce-demo.test", true),
                new PatientEmail("mateo.employee@uce-demo.test", true),
                new PatientEmail("patient@example.test", true),
                new PatientEmail("former.student@uce-demo.test", true),
                new PatientEmail("sofia.student@uce-demo.test", false)); // active student, email not verified

        assertThat(patients).allSatisfy(patient -> {
            BillingDecision decision = billingResolver.resolve(id, patient);
            assertThat(decision.mode()).isEqualTo(BillingMode.SANDBOX_PAYMENT_REQUIRED);
            assertThat(decision.price()).contains(new PriceSnapshot(1500, "USD"));
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"tariff\": {\"amountMinor\": 2500, \"currency\": \"USD\"}}", "{\"tariff\": null}"})
    void changingOrRemovingTheTariffKeepsThePastBookingsAndPayments(String tariffChange) throws Exception {
        UUID id = UUID.fromString(create("Medicina General"));
        String unit = PATH + "/" + id;
        change(unit, "{\"tariff\": {\"amountMinor\": 1500, \"currency\": \"USD\"}}");
        insertHistory(id);
        List<String> unitBefore = rows("catalog.care_units");
        List<String> historyBefore = history();

        change(unit, tariffChange);

        assertThat(rows("catalog.care_units")).isNotEqualTo(unitBefore);
        assertThat(history()).hasSize(9).isEqualTo(historyBefore);
    }

    @Test
    void theLongestTextsAreAccepted() throws Exception {
        // PostgreSQL counts characters, so a character outside the basic plane counts as one.
        asAdmin(post(PATH).content("""
                {"name": "%s", "description": "%s", "type": "%s"}
                """.formatted("😀".repeat(150), "ñ".repeat(500), "T".repeat(50))))
                .andExpect(status().isCreated());
    }

    /** Inserts a professional of the unit and four past bookings of 15.00 USD, one per payment status. */
    private void insertHistory(UUID careUnit) {
        UUID professional = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO catalog.professionals (id, user_id, care_unit_id, display_name)
                VALUES (?, ?, ?, 'Dra. Ana Torres')
                """).params(professional, UUID.randomUUID(), careUnit).update();
        insertPaidAppointment(careUnit, professional, "2027-03-01T14:00:00Z", "PENDING", "PENDING");
        insertPaidAppointment(careUnit, professional, "2027-03-01T14:15:00Z", "ATTENDED", "SUCCEEDED");
        insertPaidAppointment(careUnit, professional, "2027-03-01T14:30:00Z", "CANCELLED", "FAILED");
        insertPaidAppointment(careUnit, professional, "2027-03-01T14:45:00Z", "CANCELLED", "EXPIRED");
    }

    private void insertPaidAppointment(
            UUID careUnit, UUID professional, String start, String status, String paymentStatus) {
        UUID appointment = UUID.randomUUID();
        OffsetDateTime startTime = OffsetDateTime.parse(start);
        jdbc.sql("""
                INSERT INTO scheduling.appointments
                    (id, patient_id, professional_id, care_unit_id, start_time, end_time, status, billing_mode)
                VALUES (?, ?, ?, ?, ?, ?, ?, 'SANDBOX_PAYMENT_REQUIRED')
                """)
                .params(appointment, UUID.randomUUID(), professional, careUnit, startTime,
                        startTime.plusMinutes(15), status)
                .update();
        jdbc.sql("""
                INSERT INTO payment.payments (id, appointment_id, amount_minor, currency, status, expires_at)
                VALUES (?, ?, 1500, 'USD', ?, ?)
                """)
                .params(UUID.randomUUID(), appointment, paymentStatus, startTime)
                .update();
    }

    private List<String> history() {
        return Stream.of("catalog.professionals", "scheduling.appointments", "payment.payments")
                .flatMap(table -> rows(table).stream())
                .toList();
    }

    /** Every column of every row, to check that nothing changed. */
    private List<String> rows(String table) {
        return jdbc.sql("SELECT t::text FROM " + table + " t ORDER BY id").query(String.class).list();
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
