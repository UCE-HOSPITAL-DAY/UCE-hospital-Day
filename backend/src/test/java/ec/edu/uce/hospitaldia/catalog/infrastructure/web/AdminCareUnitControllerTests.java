package ec.edu.uce.hospitaldia.catalog.infrastructure.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import ec.edu.uce.hospitaldia.catalog.application.CatalogRepository;
import ec.edu.uce.hospitaldia.catalog.application.DuplicateCareUnitNameException;
import ec.edu.uce.hospitaldia.catalog.domain.CareUnit;
import ec.edu.uce.hospitaldia.catalog.domain.ServiceTariff;
import ec.edu.uce.hospitaldia.shared.security.Role;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * Checks the HTTP contract of the care unit administration with the real use cases, because part of
 * the validation belongs to the domain. Only the repository and the transactions are mocked.
 */
@SpringBootTest(classes = BackendApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminCareUnitControllerTests {

    private static final String PATH = "/api/v1/admin/units";
    private static final UUID ID = UUID.randomUUID();
    private static final String UNIT_PATH = PATH + "/" + ID;
    private static final ServiceTariff TARIFF = new ServiceTariff(1500, "USD");
    private static final CareUnit UNIT =
            new CareUnit(ID, "Medicina General", "Consulta", "MEDICAL", true, Optional.of(TARIFF));
    private static final String VALID_BODY =
            "{\"name\": \"Medicina General\", \"description\": \"Consulta\", \"type\": \"MEDICAL\"}";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CatalogRepository repository;

    @MockitoBean
    private PlatformTransactionManager transactionManager;

    @BeforeEach
    void anExistingUnit() {
        given(repository.findCareUnitById(ID)).willReturn(Optional.of(UNIT));
        given(repository.findCareUnitForUpdate(ID)).willReturn(Optional.of(UNIT));
        given(repository.deactivateCareUnit(ID)).willReturn(true);
        given(repository.activateCareUnit(ID)).willReturn(true);
    }

    @Test
    void listsActiveAndInactiveUnitsByPage() throws Exception {
        CareUnit inactive = new CareUnit(UUID.randomUUID(), "Nutrición", "", "NUTRITION", false);
        given(repository.findCareUnits(2, 2)).willReturn(List.of(UNIT, inactive));
        given(repository.countCareUnits()).willReturn(4L);

        perform(Role.ADMIN, get(PATH).param("page", "1").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"items": [
                          {"id": "%s", "name": "Medicina General", "description": "Consulta", "type": "MEDICAL",
                           "active": true, "tariff": {"amountMinor": 1500, "currency": "USD"}},
                          {"id": "%s", "name": "Nutrición", "description": "", "type": "NUTRITION",
                           "active": false, "tariff": null}],
                         "page": 1, "size": 2, "totalItems": 4}
                        """.formatted(ID, inactive.id()), true));
    }

    @ParameterizedTest
    @ValueSource(strings = {"?page=-1", "?size=0", "?size=51", "?page=abc"})
    void anInvalidPageReturns400(String query) throws Exception {
        assertCommonError(perform(Role.ADMIN, get(PATH + query)), 400, "MALFORMED_REQUEST", PATH);
    }

    @Test
    void createsAUnitWithATariff() throws Exception {
        given(repository.findCareUnitById(any())).willReturn(Optional.of(UNIT));

        perform(Role.ADMIN, post(PATH).content("""
                {"name": "Medicina General", "description": "Consulta", "type": "MEDICAL",
                 "tariff": {"amountMinor": 1500, "currency": "USD"}}"""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(ID.toString()))
                .andExpect(jsonPath("$.tariff.amountMinor").value(1500));

        verify(repository).insertCareUnit(argThat(unit ->
                unit.active() && unit.name().equals("Medicina General") && unit.tariff().equals(Optional.of(TARIFF))));
    }

    @Test
    void returnsAnInactiveUnit() throws Exception {
        given(repository.findCareUnitById(ID)).willReturn(Optional.of(UNIT.deactivate()));

        perform(Role.ADMIN, get(UNIT_PATH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Medicina General"))
                .andExpect(jsonPath("$.active").value(false));
    }

    static Stream<Arguments> tariffChanges() {
        return Stream.of(
                Arguments.of("{\"tariff\": {\"amountMinor\": 2500, \"currency\": \"USD\"}}",
                        Optional.of(new ServiceTariff(2500, "USD"))),
                Arguments.of("{\"tariff\": null}", Optional.empty()),
                Arguments.of("{}", Optional.of(TARIFF)));
    }

    @ParameterizedTest
    @MethodSource("tariffChanges")
    void patchReplacesRemovesOrKeepsTheTariff(String body, Optional<ServiceTariff> expected) throws Exception {
        perform(Role.ADMIN, patch(UNIT_PATH).content(body)).andExpect(status().isOk());

        verify(repository).updateCareUnitDetails(
                new CareUnit(ID, "Medicina General", "Consulta", "MEDICAL", true, expected));
        verify(repository, never()).deactivateCareUnit(any());
        verify(repository, never()).activateCareUnit(any());
    }

    @Test
    void patchDeactivatesAndActivates() throws Exception {
        perform(Role.ADMIN, patch(UNIT_PATH).content("{\"active\": false}")).andExpect(status().isOk());
        verify(repository).deactivateCareUnit(ID);

        perform(Role.ADMIN, patch(UNIT_PATH).content("{\"active\": true}")).andExpect(status().isOk());
        verify(repository).activateCareUnit(ID);
    }

    static Stream<String> invalidFields() {
        return Stream.of(
                "\"name\": null",
                "\"name\": \" \"",
                "\"name\": \"" + "a".repeat(151) + "\"",
                "\"name\": \"a\\u0000b\"",
                "\"description\": null",
                "\"description\": \"" + "a".repeat(501) + "\"",
                "\"type\": null",
                "\"type\": \"\"",
                "\"type\": \"" + "a".repeat(51) + "\"",
                "\"tariff\": {\"amountMinor\": 0, \"currency\": \"USD\"}",
                "\"tariff\": {\"amountMinor\": -1, \"currency\": \"USD\"}",
                "\"tariff\": {\"amountMinor\": 15.5, \"currency\": \"USD\"}",
                "\"tariff\": {\"amountMinor\": 99999999999999999999, \"currency\": \"USD\"}",
                "\"tariff\": {\"amountMinor\": \"1500\", \"currency\": \"USD\"}",
                "\"tariff\": {\"amountMinor\": 1500, \"currency\": \"EUR\"}",
                "\"tariff\": {\"amountMinor\": 1500}",
                "\"tariff\": {\"currency\": \"USD\"}",
                "\"tariff\": {}",
                "\"tariff\": 1500");
    }

    @ParameterizedTest
    @MethodSource("invalidFields")
    void invalidDataReturns400AndNothingIsWritten(String invalidField) throws Exception {
        // In a JSON object with a repeated key the last value wins.
        String createBody = VALID_BODY.replace("}", ", " + invalidField + "}");

        assertCommonError(perform(Role.ADMIN, post(PATH).content(createBody)), 400, "MALFORMED_REQUEST", PATH);
        assertCommonError(perform(Role.ADMIN, patch(UNIT_PATH).content("{" + invalidField + "}")),
                400, "MALFORMED_REQUEST", UNIT_PATH);

        assertNothingWritten();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "",
        "{not json",
        "{\"description\": \"\", \"type\": \"MEDICAL\"}",
        "{\"name\": \"Psicología\", \"type\": \"MEDICAL\"}",
        "{\"name\": \"Psicología\", \"description\": \"\"}"
    })
    void creatingWithAMissingFieldReturns400(String body) throws Exception {
        assertCommonError(perform(Role.ADMIN, post(PATH).content(body)), 400, "MALFORMED_REQUEST", PATH);

        assertNothingWritten();
    }

    @Test
    void anInvalidActiveFlagOrIdReturns400() throws Exception {
        assertCommonError(perform(Role.ADMIN, patch(UNIT_PATH).content("{\"active\": null}")),
                400, "MALFORMED_REQUEST", UNIT_PATH);
        assertCommonError(perform(Role.ADMIN, get(PATH + "/not-a-uuid")),
                400, "MALFORMED_REQUEST", PATH + "/not-a-uuid");
    }

    @Test
    void theErrorNamesTheInvalidField() throws Exception {
        perform(Role.ADMIN, patch(UNIT_PATH).content("{\"name\": \"" + "a".repeat(151) + "\"}"))
                .andExpect(jsonPath("$.message").value("name must have at most 150 characters"));
    }

    @Test
    void anUnknownUnitReturns404() throws Exception {
        String path = PATH + "/" + UUID.randomUUID();

        assertCommonError(perform(Role.ADMIN, get(path)), 404, "NOT_FOUND", path);
        assertCommonError(perform(Role.ADMIN, patch(path).content("{\"active\": false}")), 404, "NOT_FOUND", path);
    }

    @Test
    void aRepeatedNameReturns409WithoutSqlDetails() throws Exception {
        DuplicateCareUnitNameException duplicate =
                new DuplicateCareUnitNameException("Medicina General", new DuplicateKeyException("secret-sql"));
        willThrow(duplicate).given(repository).insertCareUnit(any());
        willThrow(duplicate).given(repository).updateCareUnitDetails(any());

        assertCommonError(perform(Role.ADMIN, post(PATH).content(VALID_BODY)), 409, "CARE_UNIT_NAME_TAKEN", PATH)
                .andExpect(content().string(not(containsString("secret-sql"))));
        assertCommonError(perform(Role.ADMIN, patch(UNIT_PATH).content(VALID_BODY)),
                409, "CARE_UNIT_NAME_TAKEN", UNIT_PATH);
    }

    @Test
    void withoutTokenReturns401() throws Exception {
        for (MockHttpServletRequestBuilder request : everyEndpoint()) {
            mockMvc.perform(request.contentType(MediaType.APPLICATION_JSON)).andExpect(status().isUnauthorized());
        }

        verifyNoInteractions(repository);
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"PATIENT", "PROFESSIONAL"})
    void otherRolesAreForbidden(Role role) throws Exception {
        for (MockHttpServletRequestBuilder request : everyEndpoint()) {
            perform(role, request).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
        }

        verifyNoInteractions(repository);
    }

    private static List<MockHttpServletRequestBuilder> everyEndpoint() {
        return List.of(get(PATH), post(PATH).content(VALID_BODY), get(UNIT_PATH),
                patch(UNIT_PATH).content("{\"active\": false}"));
    }

    private void assertNothingWritten() {
        verify(repository, never()).insertCareUnit(any());
        verify(repository, never()).updateCareUnitDetails(any());
    }

    private ResultActions perform(Role role, MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request
                .with(jwt().authorities(new SimpleGrantedAuthority(role.authority())))
                .contentType(MediaType.APPLICATION_JSON));
    }

    private static ResultActions assertCommonError(ResultActions result, int status, String code, String path)
            throws Exception {
        return result.andExpect(status().is(status))
                .andExpect(jsonPath("$.status").value(status))
                .andExpect(jsonPath("$.code").value(code))
                .andExpect(jsonPath("$.message").isNotEmpty())
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(jsonPath("$.path").value(path));
    }
}
