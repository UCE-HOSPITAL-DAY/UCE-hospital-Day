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
import ec.edu.uce.hospitaldia.catalog.application.ProfessionalUserTakenException;
import ec.edu.uce.hospitaldia.catalog.domain.CareUnit;
import ec.edu.uce.hospitaldia.catalog.domain.Professional;
import ec.edu.uce.hospitaldia.shared.security.Role;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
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
 * Checks the HTTP contract of the professional administration with the real use cases, because part
 * of the validation belongs to the domain. Only the repository and the transactions are mocked.
 */
@SpringBootTest(classes = BackendApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminProfessionalControllerTests {

    private static final String PATH = "/api/v1/admin/professionals";
    private static final UUID ID = UUID.randomUUID();
    private static final UUID USER_ID = UUID.randomUUID();
    private static final String PROFESSIONAL_PATH = PATH + "/" + ID;
    private static final CareUnit UNIT = new CareUnit(UUID.randomUUID(), "Medicina General", "", "MEDICAL", true);
    private static final CareUnit OTHER_UNIT = new CareUnit(UUID.randomUUID(), "Odontología", "", "DENTAL", true);
    private static final Professional PROFESSIONAL = new Professional(ID, USER_ID, UNIT.id(), "Dra. Ana Torres", true);
    private static final String VALID_BODY = "{\"userId\": \"%s\", \"careUnitId\": \"%s\", \"displayName\": \"%s\"}"
            .formatted(USER_ID, UNIT.id(), "Dra. Ana Torres");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CatalogRepository repository;

    @MockitoBean
    private PlatformTransactionManager transactionManager;

    @BeforeEach
    void anExistingProfessionalAndActiveUnits() {
        given(repository.findProfessionalById(ID)).willReturn(Optional.of(PROFESSIONAL));
        given(repository.findProfessionalForUpdate(ID)).willReturn(Optional.of(PROFESSIONAL));
        given(repository.findCareUnitById(UNIT.id())).willReturn(Optional.of(UNIT));
        given(repository.findCareUnitById(OTHER_UNIT.id())).willReturn(Optional.of(OTHER_UNIT));
        given(repository.deactivateProfessional(ID)).willReturn(true);
        given(repository.activateProfessional(ID)).willReturn(true);
    }

    @Test
    void listsActiveAndInactiveProfessionalsByPage() throws Exception {
        Professional inactive =
                new Professional(UUID.randomUUID(), UUID.randomUUID(), UNIT.id(), "Dr. Luis Vera", false);
        given(repository.findProfessionals(2, 2)).willReturn(List.of(PROFESSIONAL, inactive));
        given(repository.countProfessionals()).willReturn(4L);

        perform(Role.ADMIN, get(PATH).param("page", "1").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"items": [
                          {"id": "%s", "userId": "%s", "careUnitId": "%s", "displayName": "Dra. Ana Torres",
                           "active": true},
                          {"id": "%s", "userId": "%s", "careUnitId": "%s", "displayName": "Dr. Luis Vera",
                           "active": false}],
                         "page": 1, "size": 2, "totalItems": 4}
                        """.formatted(ID, USER_ID, UNIT.id(), inactive.id(), inactive.userId(), UNIT.id()), true));
    }

    @ParameterizedTest
    @ValueSource(strings = {"?page=-1", "?size=0", "?size=51", "?page=abc"})
    void anInvalidPageReturns400(String query) throws Exception {
        assertCommonError(perform(Role.ADMIN, get(PATH + query)), 400, "MALFORMED_REQUEST", PATH);
    }

    @Test
    void createsAnActiveProfessional() throws Exception {
        given(repository.findProfessionalById(any())).willReturn(Optional.of(PROFESSIONAL));

        perform(Role.ADMIN, post(PATH).content(VALID_BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(ID.toString()))
                .andExpect(jsonPath("$.userId").value(USER_ID.toString()))
                .andExpect(jsonPath("$.active").value(true));

        verify(repository).insertProfessional(argThat(professional -> professional.active()
                && professional.userId().equals(USER_ID)
                && professional.careUnitId().equals(UNIT.id())
                && professional.displayName().equals("Dra. Ana Torres")));
    }

    @Test
    void returnsAnInactiveProfessional() throws Exception {
        given(repository.findProfessionalById(ID)).willReturn(Optional.of(PROFESSIONAL.deactivate()));

        perform(Role.ADMIN, get(PROFESSIONAL_PATH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("Dra. Ana Torres"))
                .andExpect(jsonPath("$.active").value(false));
    }

    @Test
    void patchChangesOnlyTheSentFields() throws Exception {
        perform(Role.ADMIN, patch(PROFESSIONAL_PATH).content("{\"careUnitId\": \"%s\"}".formatted(OTHER_UNIT.id())))
                .andExpect(status().isOk());

        verify(repository).updateProfessionalDetails(
                new Professional(ID, USER_ID, OTHER_UNIT.id(), "Dra. Ana Torres", true));
        verify(repository, never()).deactivateProfessional(any());
        verify(repository, never()).activateProfessional(any());
    }

    @Test
    void patchDeactivatesAndActivates() throws Exception {
        perform(Role.ADMIN, patch(PROFESSIONAL_PATH).content("{\"active\": false}")).andExpect(status().isOk());
        verify(repository).deactivateProfessional(ID);

        perform(Role.ADMIN, patch(PROFESSIONAL_PATH).content("{\"active\": true}")).andExpect(status().isOk());
        verify(repository).activateProfessional(ID);
    }

    static Stream<String> invalidFields() {
        return Stream.of(
                "\"displayName\": null",
                "\"displayName\": \" \"",
                "\"displayName\": \"" + "a".repeat(201) + "\"",
                "\"careUnitId\": null",
                "\"careUnitId\": \"not-a-uuid\"");
    }

    @ParameterizedTest
    @MethodSource("invalidFields")
    void invalidDataReturns400AndNothingIsWritten(String invalidField) throws Exception {
        // In a JSON object with a repeated key the last value wins.
        String createBody = VALID_BODY.replace("}", ", " + invalidField + "}");

        assertCommonError(perform(Role.ADMIN, post(PATH).content(createBody)), 400, "MALFORMED_REQUEST", PATH);
        assertCommonError(perform(Role.ADMIN, patch(PROFESSIONAL_PATH).content("{" + invalidField + "}")),
                400, "MALFORMED_REQUEST", PROFESSIONAL_PATH);

        assertNothingWritten();
    }

    static Stream<String> incompleteBodies() {
        return Stream.of(
                "",
                "{not json",
                "{\"careUnitId\": \"%s\", \"displayName\": \"Dra. Ana Torres\"}".formatted(UNIT.id()),
                "{\"userId\": \"%s\", \"displayName\": \"Dra. Ana Torres\"}".formatted(USER_ID),
                "{\"userId\": \"%s\", \"careUnitId\": \"%s\"}".formatted(USER_ID, UNIT.id()));
    }

    @ParameterizedTest
    @MethodSource("incompleteBodies")
    void creatingWithAMissingFieldReturns400(String body) throws Exception {
        assertCommonError(perform(Role.ADMIN, post(PATH).content(body)), 400, "MALFORMED_REQUEST", PATH);

        assertNothingWritten();
    }

    @Test
    void anInvalidActiveFlagOrIdReturns400() throws Exception {
        assertCommonError(perform(Role.ADMIN, patch(PROFESSIONAL_PATH).content("{\"active\": null}")),
                400, "MALFORMED_REQUEST", PROFESSIONAL_PATH);
        assertCommonError(perform(Role.ADMIN, get(PATH + "/not-a-uuid")),
                400, "MALFORMED_REQUEST", PATH + "/not-a-uuid");
    }

    @Test
    void theErrorNamesTheInvalidField() throws Exception {
        perform(Role.ADMIN, patch(PROFESSIONAL_PATH).content("{\"displayName\": \"" + "a".repeat(201) + "\"}"))
                .andExpect(jsonPath("$.message").value("displayName must have at most 200 characters"));
    }

    @Test
    void anUnknownProfessionalReturns404() throws Exception {
        String path = PATH + "/" + UUID.randomUUID();

        assertCommonError(perform(Role.ADMIN, get(path)), 404, "NOT_FOUND", path);
        assertCommonError(perform(Role.ADMIN, patch(path).content("{\"active\": false}")), 404, "NOT_FOUND", path);
    }

    @Test
    void aLinkedUserReturns409WithoutSqlDetails() throws Exception {
        willThrow(new ProfessionalUserTakenException(USER_ID, new DuplicateKeyException("secret-sql")))
                .given(repository).insertProfessional(any());

        assertCommonError(perform(Role.ADMIN, post(PATH).content(VALID_BODY)), 409, "PROFESSIONAL_USER_TAKEN", PATH)
                .andExpect(content().string(not(containsString("secret-sql"))));
    }

    @Test
    void anInactiveOrUnknownCareUnitReturns422AndNothingIsWritten() throws Exception {
        CareUnit closed = new CareUnit(UUID.randomUUID(), "Pediatría", "", "MEDICAL", false);
        given(repository.findCareUnitById(closed.id())).willReturn(Optional.of(closed));

        for (UUID careUnitId : List.of(closed.id(), UUID.randomUUID())) {
            String createBody = VALID_BODY.replace(UNIT.id().toString(), careUnitId.toString());
            assertCommonError(perform(Role.ADMIN, post(PATH).content(createBody)),
                    422, "CARE_UNIT_NOT_ASSIGNABLE", PATH);
            assertCommonError(perform(Role.ADMIN,
                            patch(PROFESSIONAL_PATH).content("{\"careUnitId\": \"%s\"}".formatted(careUnitId))),
                    422, "CARE_UNIT_NOT_ASSIGNABLE", PROFESSIONAL_PATH);
        }

        assertNothingWritten();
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
        return List.of(get(PATH), post(PATH).content(VALID_BODY), get(PROFESSIONAL_PATH),
                patch(PROFESSIONAL_PATH).content("{\"active\": false}"));
    }

    private void assertNothingWritten() {
        verify(repository, never()).insertProfessional(any());
        verify(repository, never()).updateProfessionalDetails(any());
        verify(repository, never()).deactivateProfessional(any());
        verify(repository, never()).activateProfessional(any());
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
