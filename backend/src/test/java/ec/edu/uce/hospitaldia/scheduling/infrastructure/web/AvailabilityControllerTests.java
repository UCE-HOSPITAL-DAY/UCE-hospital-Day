package ec.edu.uce.hospitaldia.scheduling.infrastructure.web;

import static org.mockito.BDDMockito.given;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import ec.edu.uce.hospitaldia.scheduling.application.ListAvailableSlots;
import ec.edu.uce.hospitaldia.scheduling.domain.TimeSlot;
import ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException;
import ec.edu.uce.hospitaldia.shared.security.Role;
import java.time.Instant;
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
 * Checks the HTTP contract of the availability endpoint. The use case is mocked: its rules are
 * covered by its own tests, and here only status codes, access rules and JSON are verified.
 */
@SpringBootTest(classes = BackendApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AvailabilityControllerTests {

    private static final UUID PROFESSIONAL_ID = UUID.fromString("22222222-2222-4222-8222-222222222222");
    private static final String PATH = "/api/v1/professionals/" + PROFESSIONAL_ID + "/availability";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ListAvailableSlots listAvailableSlots;

    @Test
    void patientsReceiveTheFreeSlotsInUtcWithTheDisplayTimeZone() throws Exception {
        given(listAvailableSlots.forProfessional(PROFESSIONAL_ID)).willReturn(List.of(
                new TimeSlot(Instant.parse("2026-12-16T12:30:00Z"), Instant.parse("2026-12-16T12:45:00Z"))));

        mockMvc.perform(get(PATH).with(jwtWithRole(Role.PATIENT)))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"professionalId": "%s", "timeZone": "America/Guayaquil",
                         "slots": [{"start": "2026-12-16T12:30:00Z", "end": "2026-12-16T12:45:00Z"}]}
                        """.formatted(PROFESSIONAL_ID), true));
    }

    @Test
    void withoutTokenReturns401() throws Exception {
        mockMvc.perform(get(PATH)).andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"PROFESSIONAL", "ADMIN"})
    void otherRolesAreForbidden(Role role) throws Exception {
        mockMvc.perform(get(PATH).with(jwtWithRole(role))).andExpect(status().isForbidden());
    }

    @Test
    void unknownProfessionalReturns404WithTheCommonErrorBody() throws Exception {
        given(listAvailableSlots.forProfessional(PROFESSIONAL_ID))
                .willThrow(new ResourceNotFoundException("Professional " + PROFESSIONAL_ID + " not found"));

        mockMvc.perform(get(PATH).with(jwtWithRole(Role.PATIENT)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.path").value(PATH));
    }

    @Test
    void malformedProfessionalIdReturns400() throws Exception {
        mockMvc.perform(get("/api/v1/professionals/not-a-uuid/availability").with(jwtWithRole(Role.PATIENT)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    }

    private static JwtRequestPostProcessor jwtWithRole(Role role) {
        return jwt().authorities(new SimpleGrantedAuthority(role.authority()));
    }
}