package ec.edu.uce.hospitaldia.catalog.infrastructure.web;

import static org.mockito.BDDMockito.given;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import ec.edu.uce.hospitaldia.catalog.application.CatalogQueries;
import ec.edu.uce.hospitaldia.catalog.application.ClosedDayNotice;
import ec.edu.uce.hospitaldia.shared.security.Role;
import java.time.LocalDate;
import java.util.List;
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

/** Checks the HTTP contract of the patient read of closed days (DP-355); the query is mocked. */
@SpringBootTest(classes = BackendApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ClosedDayControllerTests {

    private static final String PATH = "/api/v1/closed-days";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CatalogQueries catalogQueries;

    @Test
    void aPatientReadsOnlyTheDateAndDescriptionOfTheRange() throws Exception {
        given(catalogQueries.closedDaysBetween(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 31)))
                .willReturn(List.of(new ClosedDayNotice(LocalDate.of(2027, 1, 1), "Año Nuevo")));

        mockMvc.perform(get(PATH).param("from", "2027-01-01").param("to", "2027-01-31")
                        .with(jwtWithRole(Role.PATIENT)))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        [{"date": "2027-01-01", "description": "Año Nuevo"}]
                        """, true));
    }

    @Test
    void withoutTokenReturns401() throws Exception {
        mockMvc.perform(get(PATH).param("from", "2027-01-01").param("to", "2027-01-31"))
                .andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"PROFESSIONAL", "ADMIN"})
    void otherRolesAreForbidden(Role role) throws Exception {
        mockMvc.perform(get(PATH).param("from", "2027-01-01").param("to", "2027-01-31").with(jwtWithRole(role)))
                .andExpect(status().isForbidden());
    }

    @Test
    void aMalformedDateReturns400() throws Exception {
        mockMvc.perform(get(PATH).param("from", "01/01/2027").param("to", "2027-01-31")
                        .with(jwtWithRole(Role.PATIENT)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    }

    @Test
    void aMissingDateReturns400() throws Exception {
        mockMvc.perform(get(PATH).param("from", "2027-01-01").with(jwtWithRole(Role.PATIENT)))
                .andExpect(status().isBadRequest());
    }

    private static JwtRequestPostProcessor jwtWithRole(Role role) {
        return jwt().authorities(new SimpleGrantedAuthority(role.authority()));
    }
}
