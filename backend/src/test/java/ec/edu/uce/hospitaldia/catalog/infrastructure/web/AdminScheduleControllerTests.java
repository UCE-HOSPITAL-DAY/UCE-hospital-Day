package ec.edu.uce.hospitaldia.catalog.infrastructure.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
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
import ec.edu.uce.hospitaldia.catalog.domain.Professional;
import ec.edu.uce.hospitaldia.catalog.domain.WorkingSchedule;
import ec.edu.uce.hospitaldia.shared.security.Role;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * Checks the HTTP contract of the weekly schedule administration with the real use cases, because the
 * institutional hours belong to the domain. Only the repository and the transactions are mocked.
 */
@SpringBootTest(classes = BackendApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminScheduleControllerTests {

    private static final UUID PROFESSIONAL_ID = UUID.randomUUID();
    private static final UUID SCHEDULE_ID = UUID.randomUUID();
    private static final String SCHEDULES_PATH = "/api/v1/admin/professionals/" + PROFESSIONAL_ID + "/schedules";
    private static final String SCHEDULE_PATH = "/api/v1/admin/schedules/" + SCHEDULE_ID;
    private static final WorkingSchedule MONDAY_MORNING = new WorkingSchedule(
            SCHEDULE_ID, PROFESSIONAL_ID, DayOfWeek.MONDAY, LocalTime.of(7, 30), LocalTime.of(12, 0), true);
    private static final String VALID_BODY = "{\"day\": \"MONDAY\", \"start\": \"07:30\", \"end\": \"12:00\"}";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CatalogRepository repository;

    @MockitoBean
    private PlatformTransactionManager transactionManager;

    @BeforeEach
    void anExistingProfessionalWithABlock() {
        given(repository.findProfessionalById(PROFESSIONAL_ID)).willReturn(Optional.of(
                new Professional(PROFESSIONAL_ID, UUID.randomUUID(), UUID.randomUUID(), "Dra. Ana Torres", true)));
        given(repository.findScheduleForUpdate(SCHEDULE_ID)).willReturn(Optional.of(MONDAY_MORNING));
    }

    @Test
    void listsTheBlocksWithTheirTimesAsHoursAndMinutes() throws Exception {
        WorkingSchedule inactive = new WorkingSchedule(
                UUID.randomUUID(), PROFESSIONAL_ID, DayOfWeek.FRIDAY, LocalTime.of(12, 0), LocalTime.of(16, 0), false);
        given(repository.findSchedulesOfProfessional(PROFESSIONAL_ID)).willReturn(List.of(MONDAY_MORNING, inactive));

        perform(get(SCHEDULES_PATH))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        [{"id": "%s", "professionalId": "%s", "day": "MONDAY", "start": "07:30", "end": "12:00",
                          "active": true},
                         {"id": "%s", "professionalId": "%s", "day": "FRIDAY", "start": "12:00", "end": "16:00",
                          "active": false}]
                        """.formatted(SCHEDULE_ID, PROFESSIONAL_ID, inactive.id(), PROFESSIONAL_ID), true));
    }

    @Test
    void createsAnActiveBlock() throws Exception {
        perform(post(SCHEDULES_PATH).content(VALID_BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.professionalId").value(PROFESSIONAL_ID.toString()))
                .andExpect(jsonPath("$.day").value("MONDAY"))
                .andExpect(jsonPath("$.start").value("07:30"))
                .andExpect(jsonPath("$.end").value("12:00"))
                .andExpect(jsonPath("$.active").value(true));

        verify(repository).insertSchedule(any(WorkingSchedule.class));
    }

    @Test
    void patchChangesOnlyTheSentFields() throws Exception {
        perform(patch(SCHEDULE_PATH).content("{\"end\": \"10:00\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.start").value("07:30"))
                .andExpect(jsonPath("$.end").value("10:00"));

        verify(repository).updateSchedule(new WorkingSchedule(
                SCHEDULE_ID, PROFESSIONAL_ID, DayOfWeek.MONDAY, LocalTime.of(7, 30), LocalTime.of(10, 0), true));
    }

    @Test
    void patchDeactivatesTheBlock() throws Exception {
        perform(patch(SCHEDULE_PATH).content("{\"active\": false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        verify(repository).updateSchedule(MONDAY_MORNING.deactivate());
    }

    @Test
    void anUnknownProfessionalOrBlockReturns404() throws Exception {
        String unknownProfessional = "/api/v1/admin/professionals/" + UUID.randomUUID() + "/schedules";
        String unknownBlock = "/api/v1/admin/schedules/" + UUID.randomUUID();

        assertError(perform(get(unknownProfessional)), 404, "NOT_FOUND", unknownProfessional);
        assertError(perform(post(unknownProfessional).content(VALID_BODY)), 404, "NOT_FOUND", unknownProfessional);
        assertError(perform(patch(unknownBlock).content("{\"active\": false}")), 404, "NOT_FOUND", unknownBlock);
        assertNothingWritten();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "{\"start\": \"07:30\", \"end\": \"12:00\"}",
        "{\"day\": \"MONDAY\", \"end\": \"12:00\"}",
        "{\"day\": \"MONDAY\", \"start\": \"07:30\"}",
        "{\"day\": \"LUNES\", \"start\": \"07:30\", \"end\": \"12:00\"}",
        "{\"day\": \"MONDAY\", \"start\": \"abc\", \"end\": \"12:00\"}"
    })
    void aMissingOrMalformedFieldReturns400(String body) throws Exception {
        assertError(perform(post(SCHEDULES_PATH).content(body)), 400, "MALFORMED_REQUEST", SCHEDULES_PATH);
        assertNothingWritten();
    }

    @Test
    void aNullFieldInAChangeReturns400() throws Exception {
        assertError(perform(patch(SCHEDULE_PATH).content("{\"end\": null}")), 400, "MALFORMED_REQUEST", SCHEDULE_PATH)
                .andExpect(jsonPath("$.message").value("end must not be null"));
        assertNothingWritten();
    }

    @Test
    void aBlockOutsideTheInstitutionalHoursReturns422() throws Exception {
        String saturday = "{\"day\": \"SATURDAY\", \"start\": \"08:00\", \"end\": \"10:00\"}";

        assertError(perform(post(SCHEDULES_PATH).content(saturday)),
                422, "SCHEDULE_OUTSIDE_INSTITUTIONAL_HOURS", SCHEDULES_PATH)
                .andExpect(jsonPath("$.message").value("day must be from Monday to Friday"));
        assertError(perform(patch(SCHEDULE_PATH).content("{\"end\": \"16:30\"}")),
                422, "SCHEDULE_OUTSIDE_INSTITUTIONAL_HOURS", SCHEDULE_PATH);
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
        return List.of(get(SCHEDULES_PATH), post(SCHEDULES_PATH).content(VALID_BODY),
                patch(SCHEDULE_PATH).content("{\"active\": false}"));
    }

    private void assertNothingWritten() {
        verify(repository, never()).insertSchedule(any());
        verify(repository, never()).updateSchedule(any());
    }

    private ResultActions perform(MockHttpServletRequestBuilder request) throws Exception {
        return perform(Role.ADMIN, request);
    }

    private ResultActions perform(Role role, MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request
                .with(jwt().authorities(new SimpleGrantedAuthority(role.authority())))
                .contentType(MediaType.APPLICATION_JSON));
    }

    private static ResultActions assertError(ResultActions result, int status, String code, String path)
            throws Exception {
        return result.andExpect(status().is(status))
                .andExpect(jsonPath("$.status").value(status))
                .andExpect(jsonPath("$.code").value(code))
                .andExpect(jsonPath("$.message").isNotEmpty())
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(jsonPath("$.path").value(path));
    }
}
