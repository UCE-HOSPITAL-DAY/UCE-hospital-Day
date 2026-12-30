package ec.edu.uce.hospitaldia.scheduling.infrastructure.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import ec.edu.uce.hospitaldia.scheduling.application.AdminAppointmentFilter;
import ec.edu.uce.hospitaldia.scheduling.application.AdminAppointmentPage;
import ec.edu.uce.hospitaldia.scheduling.application.AdminAppointmentView;
import ec.edu.uce.hospitaldia.scheduling.application.AppointmentSummary;
import ec.edu.uce.hospitaldia.scheduling.application.InvalidPageRequestException;
import ec.edu.uce.hospitaldia.scheduling.application.ListAdminAppointments;
import ec.edu.uce.hospitaldia.scheduling.application.PatientContact;
import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentStatus;
import ec.edu.uce.hospitaldia.scheduling.domain.BillingMode;
import ec.edu.uce.hospitaldia.shared.security.Role;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Checks the HTTP contract of the administrator's appointment list. The use case is mocked: its rules
 * are covered by its own tests, and here only parameters, access rules and JSON are verified.
 */
@SpringBootTest(classes = BackendApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminAppointmentControllerTests {

    private static final String PATH = "/api/v1/admin/appointments";
    private static final UUID PATIENT = UUID.randomUUID();
    private static final UUID PROFESSIONAL = UUID.randomUUID();
    private static final UUID UNIT = UUID.randomUUID();
    private static final AppointmentSummary APPOINTMENT = new AppointmentSummary(
            UUID.randomUUID(), PROFESSIONAL, UNIT, Instant.parse("2027-03-01T14:00:00Z"),
            Instant.parse("2027-03-01T14:15:00Z"), AppointmentStatus.CONFIRMED, BillingMode.FREE_STUDENT, null);

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ListAdminAppointments listAdminAppointments;

    @Test
    void theAdministratorSeesTheAppointmentsWithThePatientContact() throws Exception {
        PatientContact ana = new PatientContact("Ana Torres", "ana@uce.edu.ec");
        given(listAdminAppointments.list(any(), anyInt(), anyInt())).willReturn(
                new AdminAppointmentPage(List.of(new AdminAppointmentView(APPOINTMENT, PATIENT, ana)), 0, 20, 1));

        perform(get(PATH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].appointment.appointmentId").value(APPOINTMENT.id().toString()))
                .andExpect(jsonPath("$.items[0].appointment.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.items[0].patientId").value(PATIENT.toString()))
                .andExpect(jsonPath("$.items[0].patientName").value("Ana Torres"))
                .andExpect(jsonPath("$.items[0].patientEmail").value("ana@uce.edu.ec"))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalItems").value(1));

        verify(listAdminAppointments).list(new AdminAppointmentFilter(null, null, null, null), 0, 20);
    }

    @Test
    void theFiltersArePassedToTheUseCase() throws Exception {
        given(listAdminAppointments.list(any(), anyInt(), anyInt()))
                .willReturn(new AdminAppointmentPage(List.of(), 1, 10, 0));

        perform(get(PATH)
                        .param("professionalId", PROFESSIONAL.toString())
                        .param("careUnitId", UNIT.toString())
                        .param("date", "2027-03-01")
                        .param("status", "CANCELLED")
                        .param("page", "1")
                        .param("size", "10"))
                .andExpect(status().isOk());

        verify(listAdminAppointments).list(new AdminAppointmentFilter(
                PROFESSIONAL, UNIT, LocalDate.of(2027, 3, 1), AppointmentStatus.CANCELLED), 1, 10);
    }

    @Test
    void anInvalidPageIsAMalformedRequest() throws Exception {
        given(listAdminAppointments.list(any(), anyInt(), anyInt()))
                .willThrow(new InvalidPageRequestException("size must be between 1 and 50"));

        perform(get(PATH).param("size", "51"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    }

    @Test
    void anUnknownStatusIsAMalformedRequest() throws Exception {
        perform(get(PATH).param("status", "LOST"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));

        verifyNoInteractions(listAdminAppointments);
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"PATIENT", "PROFESSIONAL"})
    void otherRolesAreForbidden(Role role) throws Exception {
        mockMvc.perform(get(PATH).with(jwt().authorities(new SimpleGrantedAuthority(role.authority()))))
                .andExpect(status().isForbidden());

        verifyNoInteractions(listAdminAppointments);
    }

    @Test
    void withoutTokenReturns401() throws Exception {
        mockMvc.perform(get(PATH)).andExpect(status().isUnauthorized());
    }

    private ResultActions perform(MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.with(jwt().authorities(new SimpleGrantedAuthority(Role.ADMIN.authority()))));
    }
}
