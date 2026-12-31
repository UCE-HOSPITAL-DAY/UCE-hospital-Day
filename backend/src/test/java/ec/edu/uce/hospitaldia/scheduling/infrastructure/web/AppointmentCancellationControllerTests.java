package ec.edu.uce.hospitaldia.scheduling.infrastructure.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import ec.edu.uce.hospitaldia.scheduling.application.CancelAppointment;
import ec.edu.uce.hospitaldia.scheduling.application.CancelAppointmentAsAdmin;
import ec.edu.uce.hospitaldia.scheduling.application.PatientIdentityQuery;
import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentNotActiveException;
import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentNotOwnedException;
import ec.edu.uce.hospitaldia.scheduling.domain.CancellationDeadlinePassedException;
import ec.edu.uce.hospitaldia.scheduling.domain.CancellationReasonRequiredException;
import ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException;
import ec.edu.uce.hospitaldia.shared.security.Role;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Checks the HTTP contract of the cancellation endpoint. The use case is mocked: its rules are covered
 * by its own tests, and here only status codes, access rules and JSON are verified.
 */
@SpringBootTest(classes = BackendApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AppointmentCancellationControllerTests {

    private static final String SUBJECT = "kc-cancel-subject-1";
    private static final UUID PATIENT = UUID.randomUUID();
    private static final UUID APPOINTMENT = UUID.randomUUID();
    private static final String PATH = "/api/v1/appointments/" + APPOINTMENT + "/cancel";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CancelAppointment cancelAppointment;

    @MockitoBean
    private CancelAppointmentAsAdmin cancelAppointmentAsAdmin;

    @MockitoBean
    private PatientIdentityQuery patientIdentity;

    @BeforeEach
    void aPatientWithAProfile() {
        given(patientIdentity.patientIdOf(SUBJECT)).willReturn(Optional.of(PATIENT));
    }

    @Test
    void thePatientCancelsTheirAppointmentWithoutABody() throws Exception {
        cancelAs(Role.PATIENT)
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(cancelAppointment).cancel(APPOINTMENT, PATIENT);
    }

    @Test
    void withoutTokenReturns401() throws Exception {
        mockMvc.perform(patch(PATH)).andExpect(status().isUnauthorized());

        verifyNoInteractions(cancelAppointment);
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = "PROFESSIONAL")
    void otherRolesAreForbidden(Role role) throws Exception {
        assertError(cancelAs(role), 403, "FORBIDDEN");

        verifyNoInteractions(cancelAppointment, cancelAppointmentAsAdmin);
    }

    // DP-224: the ADMIN path of the same endpoint.

    @Test
    void anAdministratorCancelsWithAReasonThroughTheAdministrativeRule() throws Exception {
        cancelWithBodyAs(Role.ADMIN, "{\"reason\": \"La profesional no asistió\"}")
                .andExpect(status().isNoContent());

        verify(cancelAppointmentAsAdmin).cancel(APPOINTMENT, PATIENT, "La profesional no asistió");
        verifyNoInteractions(cancelAppointment);
    }

    @Test
    void anAdministratorWithoutAReasonGets422() throws Exception {
        willThrow(new CancellationReasonRequiredException("A reason is required"))
                .given(cancelAppointmentAsAdmin).cancel(APPOINTMENT, PATIENT, null);

        assertError(cancelAs(Role.ADMIN), 422, "CANCELLATION_REASON_REQUIRED");
    }

    @Test
    void aPatientNeverReachesTheAdministrativeRuleEvenWithAReason() throws Exception {
        cancelWithBodyAs(Role.PATIENT, "{\"reason\": \"Quiero cancelar\"}")
                .andExpect(status().isNoContent());

        verify(cancelAppointment).cancel(APPOINTMENT, PATIENT);
        verifyNoInteractions(cancelAppointmentAsAdmin);
    }

    @Test
    void anAppointmentOfAnotherPatientLooksTheSameAsOneThatDoesNotExist() throws Exception {
        willThrow(new AppointmentNotOwnedException("The appointment does not belong to this patient"))
                .given(cancelAppointment).cancel(APPOINTMENT, PATIENT);
        assertError(cancelAs(Role.PATIENT), 404, "NOT_FOUND")
                .andExpect(jsonPath("$.message").value("Appointment not found"));

        willThrow(new ResourceNotFoundException("Appointment " + APPOINTMENT + " not found"))
                .given(cancelAppointment).cancel(APPOINTMENT, PATIENT);
        assertError(cancelAs(Role.PATIENT), 404, "NOT_FOUND")
                .andExpect(jsonPath("$.message").value("Appointment not found"));
    }

    @Test
    void anAppointmentThatIsNoLongerActiveReturns409() throws Exception {
        willThrow(new AppointmentNotActiveException("A CANCELLED appointment cannot be cancelled"))
                .given(cancelAppointment).cancel(any(), any());

        assertError(cancelAs(Role.PATIENT), 409, "APPOINTMENT_NOT_ACTIVE");
    }

    @Test
    void lessThanThirtyMinutesBeforeTheStartReturns422() throws Exception {
        willThrow(new CancellationDeadlinePassedException("Too late"))
                .given(cancelAppointment).cancel(any(), any());

        assertError(cancelAs(Role.PATIENT), 422, "CANCELLATION_DEADLINE_PASSED");
    }

    @Test
    void aPatientWithoutAProfileCannotCancel() throws Exception {
        given(patientIdentity.patientIdOf(SUBJECT)).willReturn(Optional.empty());

        assertError(cancelAs(Role.PATIENT), 422, "PATIENT_PROFILE_REQUIRED");

        verifyNoInteractions(cancelAppointment);
    }

    private ResultActions cancelWithBodyAs(Role role, String body) throws Exception {
        return mockMvc.perform(patch(PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
                .with(jwt()
                        .jwt(token -> token.subject(SUBJECT))
                        .authorities(new SimpleGrantedAuthority(role.authority()))));
    }

    private ResultActions cancelAs(Role role) throws Exception {
        return mockMvc.perform(patch(PATH)
                .with(jwt()
                        .jwt(token -> token.subject(SUBJECT))
                        .authorities(new SimpleGrantedAuthority(role.authority()))));
    }

    private static ResultActions assertError(ResultActions result, int status, String code) throws Exception {
        return result
                .andExpect(status().is(status))
                .andExpect(jsonPath("$.status").value(status))
                .andExpect(jsonPath("$.code").value(code))
                .andExpect(jsonPath("$.message").isNotEmpty())
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(jsonPath("$.path").value(PATH));
    }
}
