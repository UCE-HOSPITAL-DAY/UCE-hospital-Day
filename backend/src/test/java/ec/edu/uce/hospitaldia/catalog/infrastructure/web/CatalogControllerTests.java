package ec.edu.uce.hospitaldia.catalog.infrastructure.web;

import static org.mockito.BDDMockito.given;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import ec.edu.uce.hospitaldia.catalog.application.CareUnitSummary;
import ec.edu.uce.hospitaldia.catalog.application.CatalogQueries;
import ec.edu.uce.hospitaldia.catalog.application.ProfessionalSummary;
import ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException;
import ec.edu.uce.hospitaldia.shared.security.Role;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Checks the HTTP contract of the catalog endpoints. The queries are mocked: what they return is
 * covered by their own tests, and here only status codes, access rules and JSON are verified.
 */
@SpringBootTest(classes = BackendApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CatalogControllerTests {

    private static final String UNITS_PATH = "/api/v1/units";
    private static final UUID UNIT_ID = UUID.fromString("11111111-1111-4111-8111-111111111111");
    private static final String PROFESSIONALS_PATH = UNITS_PATH + "/" + UNIT_ID + "/professionals";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CatalogQueries catalogQueries;

    @Test
    void unitsAreListedWithoutToken() throws Exception {
        given(catalogQueries.activeCareUnits())
                .willReturn(List.of(new CareUnitSummary(UNIT_ID, "Medicina General", "Consulta", "CONSULTATION")));

        mockMvc.perform(get(UNITS_PATH))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        [{"id": "%s", "name": "Medicina General", "description": "Consulta", "type": "CONSULTATION"}]
                        """.formatted(UNIT_ID), true));
    }

    @Test
    void professionalsAreListedForPatients() throws Exception {
        UUID professionalId = UUID.fromString("22222222-2222-4222-8222-222222222222");
        given(catalogQueries.activeProfessionalsOf(UNIT_ID))
                .willReturn(List.of(new ProfessionalSummary(professionalId, UNIT_ID, "Ana Torres")));

        mockMvc.perform(get(PROFESSIONALS_PATH).with(jwtWithRole(Role.PATIENT)))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        [{"id": "%s", "careUnitId": "%s", "displayName": "Ana Torres"}]
                        """.formatted(professionalId, UNIT_ID), true));
    }

    @Test
    void professionalsWithoutTokenReturn401() throws Exception {
        mockMvc.perform(get(PROFESSIONALS_PATH)).andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"PROFESSIONAL", "ADMIN"})
    void professionalsAreForbiddenForOtherRoles(Role role) throws Exception {
        mockMvc.perform(get(PROFESSIONALS_PATH).with(jwtWithRole(role))).andExpect(status().isForbidden());
    }

    @Test
    void unknownOrInactiveUnitReturns404WithTheCommonErrorBody() throws Exception {
        given(catalogQueries.activeProfessionalsOf(UNIT_ID))
                .willThrow(new ResourceNotFoundException("Care unit " + UNIT_ID + " not found"));

        mockMvc.perform(get(PROFESSIONALS_PATH).with(jwtWithRole(Role.PATIENT)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.path").value(PROFESSIONALS_PATH));
    }

    @Test
    void malformedUnitIdReturns400() throws Exception {
        mockMvc.perform(get(UNITS_PATH + "/not-a-uuid/professionals").with(jwtWithRole(Role.PATIENT)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    }

    private static JwtRequestPostProcessor jwtWithRole(Role role) {
        return jwt().authorities(new SimpleGrantedAuthority(role.authority()));
    }
}
